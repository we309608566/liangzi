#ifndef _XOPEN_SOURCE
#define _XOPEN_SOURCE 700
#endif
#include "dbc_loader.h"
#include "paradox_probe.h"

#include "thirdparty/dbf-c/dbf.h"

#include <algorithm>
#include <cerrno>
#include <cstdlib>
#if !defined(__ANDROID__)
#include <iconv.h>
#endif
#include <sstream>
#include <string>
#include <vector>

namespace {
std::string JsonEscape(const std::string& value) {
    std::string out;
    out.reserve(value.size() + 8);
    for (unsigned char ch : value) {
        switch (ch) {
            case '"': out += "\\\""; break;
            case '\\': out += "\\\\"; break;
            case '\b': out += "\\b"; break;
            case '\f': out += "\\f"; break;
            case '\n': out += "\\n"; break;
            case '\r': out += "\\r"; break;
            case '\t': out += "\\t"; break;
            default:
                if (ch < 0x20) {
                    static const char hex[] = "0123456789abcdef";
                    out += "\\u00";
                    out += hex[(ch >> 4) & 0x0f];
                    out += hex[ch & 0x0f];
                } else {
                    out += static_cast<char>(ch);
                }
        }
    }
    return out;
}

std::string GbkToUtf8(const std::string& input) {
#if defined(__ANDROID__)
    // Android's bionic iconv only exists from API 28 and does not provide GBK.
    // Keep the native layer buildable at minSdk 24; GBK decoding must be
    // performed by the managed Charset decoder when the real DBC reader lands.
    return input;
#else
    iconv_t converter = iconv_open("UTF-8", "GBK");
    if (converter == reinterpret_cast<iconv_t>(-1)) return input;
    std::string output(input.size() * 4 + 8, '\0');
    char* inPtr = const_cast<char*>(input.data());
    size_t inLeft = input.size();
    char* outPtr = output.data();
    size_t outLeft = output.size();
    const size_t result = iconv(converter, &inPtr, &inLeft, &outPtr, &outLeft);
    iconv_close(converter);
    if (result == static_cast<size_t>(-1) || inLeft != 0) return input;
    output.resize(static_cast<size_t>(outPtr - output.data()));
    return output;
#endif
}

std::string ReadField(DBF_HANDLE handle, const DBF_FIELD* field) {
    if (!field) return {};
    std::vector<char> buffer(64 * 1024, '\0');
    const size_t length = dbf_getfield(handle, field, buffer.data(), buffer.size() - 1,
                                       DBF_DATA_TYPE_ANY);
    if (length == 0) return {};
    return std::string(buffer.data(), std::min(length, buffer.size() - 1));
}

const DBF_FIELD* FindField(DBF_HANDLE handle,
                           const std::vector<std::string>& aliases) {
    for (const auto& alias : aliases) {
        const DBF_FIELD* field = dbf_getfieldptr_name(handle, alias.c_str());
        if (field) return field;
    }
    return nullptr;
}

long ParseInteger(const std::string& value) {
    errno = 0;
    char* end = nullptr;
    const long parsed = std::strtol(value.c_str(), &end, 10);
    return (errno == 0 && end != value.c_str()) ? parsed : 0;
}
}  // namespace

std::string LoadDbcTableJson(const std::string& dbPath, DbcTableKind kind) {
    Paradox7Header paradox{};
    if (ReadParadox7Header(dbPath, &paradox)) {
        std::ostringstream result;
        result << "{\"rows\":[],\"format\":\"Paradox 7\",\"header\":{"
               << "\"recordSize\":" << paradox.recordSize
               << ",\"headerSize\":" << paradox.headerSize
               << ",\"tableType\":" << static_cast<unsigned>(paradox.tableType)
               << ",\"blockSizeKiB\":" << static_cast<unsigned>(paradox.blockSizeKiB)
               << ",\"recordCount\":" << paradox.recordCount
               << ",\"fieldCount\":" << static_cast<unsigned>(paradox.fieldCount)
               << ",\"version\":" << static_cast<unsigned>(paradox.version)
               << ",\"descriptorCount\":" << paradox.fields.size()
               << "},\"error\":\"Paradox 7 recognized; record decoding not implemented\"}";
        return result.str();
    }
    DBF_OPEN options{};
    options.api = nullptr;
    options.charconv = dbf_charconv_off;
    options.tablename = nullptr;
    options.memo = TRUE;

    DBF_HANDLE handle = dbf_open(dbPath.c_str(), dbf_editmode_readonly, &options);
    if (!handle) return "{\"rows\":[],\"error\":\"DBF open failed (read-only)\"}";

    const std::vector<std::string> idAliases = kind == DbcTableKind::Monster
        ? std::vector<std::string>{"Appr", "Appearance"}
        : std::vector<std::string>{"Effect", "EffectId", "MagicID"};
    const std::vector<std::string> nameAliases = kind == DbcTableKind::Monster
        ? std::vector<std::string>{"MonName", "Name"}
        : std::vector<std::string>{"MagName", "Name"};

    const DBF_FIELD* idField = FindField(handle, idAliases);
    const DBF_FIELD* nameField = FindField(handle, nameAliases);
    if (!idField) {
        dbf_close(&handle);
        return "{\"rows\":[],\"error\":\"required Appr/Effect field not found\"}";
    }

    std::ostringstream json;
    json << "{\"rows\":[";
    bool firstRow = true;
    const dbf_uint recordCount = dbf_getrecordcount(handle);
    const dbf_uint fieldCount = dbf_getfieldcount(handle);
    for (dbf_uint rowIndex = 0; rowIndex < recordCount; ++rowIndex) {
        if (!dbf_setposition(handle, rowIndex) || dbf_isrecorddeleted(handle)) continue;

        const long id = ParseInteger(ReadField(handle, idField));
        if (id <= 0) continue;
        const std::string name = nameField ? GbkToUtf8(ReadField(handle, nameField)) : std::string();

        if (!firstRow) json << ',';
        firstRow = false;
        json << "{\"id\":" << id << ",\"name\":\"" << JsonEscape(name)
             << "\",\"fields\":{";

        bool firstField = true;
        for (dbf_uint fieldIndex = 0; fieldIndex < fieldCount; ++fieldIndex) {
            DBF_FIELD_INFO info{};
            if (!dbf_getfield_info(handle, fieldIndex, &info)) continue;
            const DBF_FIELD* field = dbf_getfieldptr(handle, fieldIndex);
            if (!field) continue;
            const auto fieldNameEnd = std::find(info.name, info.name + sizeof(info.name), '\0');
            std::string fieldName(info.name, fieldNameEnd);
            std::string fieldValue = GbkToUtf8(ReadField(handle, field));
            if (!firstField) json << ',';
            firstField = false;
            json << "\"" << JsonEscape(fieldName) << "\":\""
                 << JsonEscape(fieldValue) << "\"";
        }
        json << "}}";
    }
    json << "],\"error\":\"\"}";
    dbf_close(&handle);
    return json.str();
}
