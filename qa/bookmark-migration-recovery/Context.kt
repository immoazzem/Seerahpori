package android.content

import java.io.File
import java.util.Properties
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

// Host-only model of SharedPreferences' documented memory/disk split.
// Disk is a real temporary properties file, not Android preference XML.
class Context(private val file:File) {
    companion object {
        const val MODE_PRIVATE=0
        private val registry=ConcurrentHashMap<String,Prefs>()
    }
    fun getSharedPreferences(name:String,mode:Int):Prefs {
        check(mode==MODE_PRIVATE && name.matches(Regex("[A-Za-z0-9_-]+")))
        val f=if(name=="shelf") file else File(file.parentFile,file.name+"."+name)
        return registry.computeIfAbsent(f.canonicalPath) { Prefs(f) }
    }
}
class Gate(val mode:String) {
    val pending=CountDownLatch(1)
    val release=CountDownLatch(1)
    val attempts=AtomicInteger()
    @Volatile var method=""
    fun stage(which:String) { method=which; attempts.incrementAndGet();pending.countDown() }
}
class Prefs(private val file:File) {
    private fun load()=Properties().also { p->if(file.exists()) file.inputStream().use { p.load(it) } }
    private fun copy(p:Properties)=Properties().also { it.putAll(p) }
    @Volatile private var memory=load()
    @Volatile var gate:Gate?=null
    // Test-only hook at explicit boundaries. False before disk simulates a negative
    // result after cached memory changed; halt after disk simulates process loss.
    var commitHook:((Map<String,String?>,String)->Boolean)?=null
    val all:Map<String,Any?> get()=memory.stringPropertyNames().associateWith { Unit }
    fun contains(k:String)=memory.containsKey(k)
    private fun unpack(p:Properties,k:String,tag:String):String? {
        val v=p.getProperty(k)?:return null
        if(!v.startsWith(tag))throw ClassCastException(k)
        return v.removePrefix(tag)
    }
    fun getInt(k:String,d:Int)=unpack(memory,k,"i:")?.toInt()?:d
    fun getBoolean(k:String,d:Boolean)=unpack(memory,k,"b:")?.toBooleanStrict()?:d
    fun getString(k:String,d:String?)=unpack(memory,k,"s:")?:d
    fun diskString(k:String,d:String?)=unpack(load(),k,"s:")?:d
    fun diskInt(k:String,d:Int)=unpack(load(),k,"i:")?.toInt()?:d
    fun diskBoolean(k:String,d:Boolean)=unpack(load(),k,"b:")?.toBooleanStrict()?:d
    @Synchronized private fun publish(ops:Map<String,String?>):Properties {
        val p=copy(memory)
        for((k,v) in ops) if(v==null)p.remove(k) else p.setProperty(k,v)
        memory=p
        return p
    }
    @Synchronized private fun persist(p:Properties) { file.outputStream().use { p.store(it,null) } }
    fun edit()=Editor()
    inner class Editor {
        private val ops=linkedMapOf<String,String?>()
        fun putInt(k:String,v:Int)=apply{ops[k]="i:"+v}
        fun putBoolean(k:String,v:Boolean)=apply{ops[k]="b:"+v}
        fun putString(k:String,v:String)=apply{ops[k]="s:"+v}
        fun remove(k:String)=apply{ops[k]=null}
        fun apply() {
            val p=publish(ops)
            val boundary=gate?.takeIf {"saved" in ops}
            if(boundary!=null) {
                boundary.stage("apply")
                // Pending async apply or simulated disk failure. No disk result.
                return
            }
            // Deliberately persists the entire cached map, including other dirty keys.
            persist(p)
        }
        fun commit():Boolean {
            val p=publish(ops)
            if(commitHook?.invoke(ops.toMap(),"after-memory")==false)return false
            val boundary=gate?.takeIf {"saved" in ops}
            if(boundary!=null) {
                boundary.stage("commit")
                if(boundary.mode=="failure") return false
                check(boundary.release.await(10,TimeUnit.SECONDS)) { "Commit test gate timed out" }
            }
            persist(p)
            commitHook?.invoke(ops.toMap(),"after-disk")
            return true
        }
    }
}
