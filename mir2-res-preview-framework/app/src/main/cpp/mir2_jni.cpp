#include <jni.h>
#include <android/native_window.h>
#include <android/native_window_jni.h>
#include <EGL/egl.h>
#include <swappy/swappyGL.h>
extern "C" {
#include <libdbf/libdbf.h>
}
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <sstream>
#include <string>
#include <vector>
#include <sys/stat.h>

namespace {
ANativeWindow* g_swappyWindow = nullptr;
bool g_swappyInitialized = false;
}

extern "C" JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM*, void*) {
    return JNI_VERSION_1_6;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_mir2_preview_SwappyFrameView_nativeInitSwappy(
        JNIEnv* env, jobject, jobject activity, jobject surface) {
    if (!g_swappyInitialized) {
        g_swappyInitialized = SwappyGL_init(env, activity);
    }
    ANativeWindow* window = ANativeWindow_fromSurface(env, surface);
    if (window == nullptr) return JNI_FALSE;

    if (g_swappyWindow != nullptr) {
        ANativeWindow_release(g_swappyWindow);
    }
    g_swappyWindow = window;
    if (g_swappyInitialized) {
        SwappyGL_setWindow(g_swappyWindow);
        return SwappyGL_isEnabled() ? JNI_TRUE : JNI_FALSE;
    }
    return JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_mir2_preview_SwappyFrameView_nativeSwap(JNIEnv*, jobject) {
    const EGLDisplay display = eglGetCurrentDisplay();
    const EGLSurface surface = eglGetCurrentSurface(EGL_DRAW);
    if (display == EGL_NO_DISPLAY || surface == EGL_NO_SURFACE) return JNI_FALSE;

    if (g_swappyInitialized && SwappyGL_isEnabled()) {
        return SwappyGL_swap(display, surface) ? JNI_TRUE : JNI_FALSE;
    }
    return eglSwapBuffers(display, surface) == EGL_TRUE ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_mir2_preview_SwappyFrameView_nativeDestroySwappy(JNIEnv*, jobject) {
    if (g_swappyInitialized) {
        SwappyGL_destroy();
        g_swappyInitialized = false;
    }
    if (g_swappyWindow != nullptr) {
        ANativeWindow_release(g_swappyWindow);
        g_swappyWindow = nullptr;
    }
}


namespace {
uint16_t readLe16(const unsigned char* p) {
    return static_cast<uint16_t>(p[0] | (static_cast<uint16_t>(p[1]) << 8));
}
uint32_t readLe32(const unsigned char* p) {
    return static_cast<uint32_t>(p[0]) |
           (static_cast<uint32_t>(p[1]) << 8) |
           (static_cast<uint32_t>(p[2]) << 16) |
           (static_cast<uint32_t>(p[3]) << 24);
}
bool isSupportedDbfVersion(unsigned char version) {
    switch (version) {
        case 0x02: case 0x03: case 0x04: case 0x05:
        case 0x30: case 0x83: case 0x8B: case 0x8E: case 0xF5:
            return true;
        default:
            return false;
    }
}
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_mir2_preview_DbfNative_inspect(JNIEnv* env, jobject, jstring javaPath) {
    if (javaPath == nullptr) return env->NewStringUTF("DBF: empty path");
    const char* path = env->GetStringUTFChars(javaPath, nullptr);
    if (path == nullptr) return env->NewStringUTF("DBF: path encoding failed");

    std::ostringstream out;
    struct stat st {};
    unsigned char header[32] = {};
    FILE* file = std::fopen(path, "rb");
    if (file == nullptr || std::fread(header, 1, sizeof(header), file) != sizeof(header) ||
        ::stat(path, &st) != 0) {
        if (file != nullptr) std::fclose(file);
        out << "DBF: unreadable or shorter than 32-byte dBASE header";
    } else {
        std::fclose(file);
        const unsigned char version = header[0];
        const uint64_t fileSize = static_cast<uint64_t>(st.st_size);
        const uint16_t paradoxRecordSize = readLe16(header);
        const uint16_t paradoxHeaderSize = readLe16(header + 2);
        const unsigned char paradoxFileType = header[4];
        const unsigned char paradoxMaxTableSize = header[5];
        const uint32_t paradoxRows = readLe32(header + 6);
        const bool isParadoxTable = paradoxFileType == 0x02 &&
            paradoxRecordSize > 0 && paradoxHeaderSize >= 512 &&
            paradoxHeaderSize <= fileSize && paradoxMaxTableSize >= 1 &&
            paradoxMaxTableSize <= 4 && paradoxRows > 0;

        const uint32_t rows = readLe32(header + 4);
        const uint16_t headerLength = readLe16(header + 8);
        const uint16_t recordLength = readLe16(header + 10);
        const uint64_t maxRows = recordLength == 0 || fileSize < headerLength
            ? 0 : (fileSize - headerLength) / recordLength;

        if (isParadoxTable) {
            out << "Paradox .DB table detected: rows=" << paradoxRows
                << ", recordSize=" << paradoxRecordSize
                << ", headerSize=" << paradoxHeaderSize
                << ", maxTableSize=" << static_cast<unsigned int>(paradoxMaxTableSize)
                << "; libdbf/dBASE reader is not applicable; skipped without modifying the file";
        } else if (!isSupportedDbfVersion(version) || headerLength < 33 ||
            headerLength > fileSize || recordLength < 1 ||
            ((headerLength - 33) % 32) != 0 ||
            rows > maxRows) {
            out << "DBF: not a supported dBASE file (header=0x"
                << std::hex << static_cast<unsigned int>(version)
                << std::dec << "); skipped safely";
        } else {
            P_DBF* dbf = dbf_Open(path);
            if (dbf == nullptr) {
                out << "DBF: dBASE header recognized, but libdbf rejected the file";
            } else {
                const int numRows = dbf_NumRows(dbf);
                const int numCols = dbf_NumCols(dbf);
                out << "dBASE rows=" << numRows << ", columns=" << numCols;
                const int limit = numCols < 16 ? numCols : 16;
                for (int i = 0; i < limit; ++i) {
                    const char* rawName = dbf_ColumnName(dbf, i);
                    std::string name = rawName == nullptr ? "" : std::string(rawName, 11);
                    while (!name.empty() && (name.back() == '\0' || name.back() == ' ')) name.pop_back();
                    out << "\n" << name << " [" << dbf_ColumnType(dbf, i)
                        << ", " << dbf_ColumnSize(dbf, i)
                        << ", decimals=" << dbf_ColumnDecimals(dbf, i) << "]";
                }
                if (numCols > limit) out << "\n…";
                const int recordLength = dbf_RecordLength(dbf);
                if (numRows > 0 && recordLength > 0 && recordLength <= 65536) {
                    std::vector<char> record(static_cast<size_t>(recordLength));
                    if (dbf_ReadRecord(dbf, record.data(), recordLength) >= 0 && record[0] != '*') {
                        out << "\nfirst record:";
                        int offset = 1;
                        const int valueLimit = numCols < 8 ? numCols : 8;
                        for (int i = 0; i < valueLimit; ++i) {
                            const int fieldSize = dbf_ColumnSize(dbf, i);
                            if (fieldSize <= 0 || offset + fieldSize > recordLength) break;
                            std::string value(record.data() + offset, static_cast<size_t>(fieldSize));
                            while (!value.empty() && (value.back() == '\0' || value.back() == ' ')) value.pop_back();
                            const char* fieldName = dbf_ColumnName(dbf, i);
                            std::string safeName = fieldName == nullptr ? "" : std::string(fieldName, 11);
                            while (!safeName.empty() && (safeName.back() == '\\0' || safeName.back() == ' ')) safeName.pop_back();
                            out << "\n  " << safeName << "=" << value;
                            offset += fieldSize;
                        }
                    }
                }
                dbf_Close(dbf);
            }
        }
    }
    env->ReleaseStringUTFChars(javaPath, path);
    return env->NewStringUTF(out.str().c_str());
}
