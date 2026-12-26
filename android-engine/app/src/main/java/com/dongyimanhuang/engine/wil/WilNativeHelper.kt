package com.dongyimanhuang.engine.wil

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.dongyimanhuang.engine.MainActivity
import java.util.LinkedHashMap
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

data class WilFrameInfo(val index:Int,val offset:Int,val width:Int,val height:Int,val px:Int,val py:Int,val recordSize:Int)

object WilNativeHelper {
    const val rootPath = "/storage/emulated/0/mir2"
    // Android storage is case-sensitive. The target resource contract is /mir2/data.
    private const val DATA = "$rootPath/data"
    private const val TAG = "WilNative"
    private val main = Handler(Looper.getMainLooper())
    private val counts = ConcurrentHashMap<String, Int>()
    private val infos = ConcurrentHashMap<String, Map<Int, WilFrameInfo>>()
    private val pending = ConcurrentHashMap.newKeySet<String>()
    private val callbacks = ConcurrentHashMap<String, MutableList<(Bitmap?) -> Unit>>()
    private val executor = ThreadPoolExecutor(2, 2, 0L, TimeUnit.MILLISECONDS, ArrayBlockingQueue(32))
    private val cache = object : LinkedHashMap<String, Bitmap>(12, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean = size > 12
    }
    fun imageCount(libFileName:String):Int = count(libFileName.substringBeforeLast('.'))
    fun setKnownFrameCounts(values:Map<String,Int>) { values.forEach { (k,v) -> counts[k.lowercase()] = v } }
    fun decodeFrameAsync(libFileName:String,index:Int,callback:(Bitmap?)->Unit) =
        decodeAsync(libFileName.substringBeforeLast('.'),index,callback)
    fun count(lib:String):Int = counts.getOrPut(lib.lowercase()) {
        runCatching { MainActivity.getWilImageCountNative(DATA,lib) }
            .onFailure { Log.e(TAG,"count failed: $lib",it) }.getOrDefault(0)
            .also { Log.i(TAG,"imageCount library=$lib count=$it") }
    }
    private fun parseIndexRows(raw:IntArray?):List<WilFrameInfo> {
        if(raw==null)return emptyList()
        val out=ArrayList<WilFrameInfo>(raw.size/7)
        var i=0
        while(i+6<raw.size){
            out += WilFrameInfo(raw[i],raw[i+1],raw[i+2],raw[i+3],raw[i+4],raw[i+5],raw[i+6])
            i+=7
        }
        return out
    }
    /** Reads the WIX table and WIL record headers without applying pixel/dimension validation. */
    fun loadRawIndexInfo(lib:String):List<WilFrameInfo> =
        runCatching { parseIndexRows(MainActivity.getWilRawIndexInfoNative(DATA,lib)) }
            .onFailure { Log.e(TAG,"raw index info failed: $lib",it) }.getOrDefault(emptyList())

    /** Normal preview metadata still comes from the strict, render-compatible native loader. */
    fun loadIndexInfo(lib:String):Map<Int,WilFrameInfo> {
        infos[lib.lowercase()]?.let{return it}
        val out=runCatching {
            parseIndexRows(MainActivity.getWilIndexInfoNative(DATA,lib))
                .filter { it.width>0&&it.height>0 }
                .associateBy { it.index }
        }.onFailure { Log.e(TAG,"index info failed: $lib",it) }.getOrDefault(emptyMap())
        infos[lib.lowercase()]=out
        return out
    }
    fun decodeAsync(lib:String,index:Int,callback:(Bitmap?)->Unit) {
        val key=lib.lowercase()+":"+index
        synchronized(cache){cache[key]?.let{main.post{callback(it)};return}}
        synchronized(callbacks){callbacks.getOrPut(key){mutableListOf()}.add(callback);if(!pending.add(key))return}
        try {
            executor.execute {
                val bitmap=try {
                    val p=MainActivity.decodeWilImageNative(DATA,lib,index)
                    if(p!=null&&p.size>=3&&p[0] in 1..8192&&p[1] in 1..8192&&
                        p.size.toLong()==2L+p[0].toLong()*p[1].toLong())
                        Bitmap.createBitmap(p,2,p[0],p[0],p[1],Bitmap.Config.ARGB_8888) else null
                } catch(t:Throwable){Log.w(TAG,"decode failed $lib@$index",t);null}
                if(bitmap!=null)synchronized(cache){cache[key]=bitmap}
                val waiting=synchronized(callbacks){callbacks.remove(key).orEmpty()}
                pending.remove(key)
                main.post{waiting.forEach{it(bitmap)}}
            }
        } catch(e:RejectedExecutionException) {
            pending.remove(key)
            val waiting=synchronized(callbacks){callbacks.remove(key).orEmpty()}
            Log.w(TAG,"decode queue full $lib@$index")
            main.post{waiting.forEach{it(null)}}
        }
    }
}
