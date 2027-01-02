package android.content

import java.nio.file.Path
import java.util.Properties
import java.io.File
// Synthetic, synchronous typed map on disk. getInt throws for a non-integer
// value, like the SharedPreferences API contract. Not Android or its XML format.
class Context(private val file: File) {
    companion object { const val MODE_PRIVATE=0 }
    fun getSharedPreferences(name:String,mode:Int):Prefs {
        check(name=="shelf" && mode==MODE_PRIVATE)
        return Prefs(file)
    }
}
class Prefs(private val file:File) {
    private fun read()=Properties().also { p -> if(file.exists()) file.inputStream().use { p.load(it) } }
    val all: Map<String,Any?> get()=read().stringPropertyNames().associateWith { Unit }
    private fun unpack(k:String,tag:String):String? {
        val v=read().getProperty(k)?:return null
        if(!v.startsWith(tag)) throw ClassCastException(k)
        return v.removePrefix(tag)
    }
    fun getInt(k:String,d:Int)=unpack(k,"i:")?.toInt()?:d
    fun getBoolean(k:String,d:Boolean)=unpack(k,"b:")?.toBooleanStrict()?:d
    fun getString(k:String,d:String?)=unpack(k,"s:")?:d
    fun edit()=Editor()
    inner class Editor {
        private val ops=linkedMapOf<String,String?>()
        fun putInt(k:String,v:Int)=apply { ops[k]="i:"+v }
        fun putBoolean(k:String,v:Boolean)=apply { ops[k]="b:"+v }
        fun putString(k:String,v:String)=apply { ops[k]="s:"+v }
        fun remove(k:String)=apply { ops[k]=null }
        fun apply() {
            val p=read(); for((k,v) in ops) if(v==null) p.remove(k) else p.setProperty(k,v)
            file.outputStream().use { p.store(it,null) }
        }
    }
}
