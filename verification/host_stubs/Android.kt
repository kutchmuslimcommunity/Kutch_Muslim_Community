package android.content
class Context {
    companion object { const val MODE_PRIVATE = 0 }
    val contentResolver=Any()
    val applicationContext get()=this
    fun getSharedPreferences(name:String, mode:Int)=Prefs.instances.getOrPut(name){Prefs()}
}
class Prefs {
    companion object { val instances=mutableMapOf<String,Prefs>() }
    private val values=mutableMapOf<String,Any>()
    val all: Map<String,Any> get()=values.toMap()
    fun getString(key:String, fallback:String?):String?=values[key] as? String ?: fallback
    fun getLong(key:String, fallback:Long):Long=values[key] as? Long ?: fallback
    fun getInt(key:String, fallback:Int):Int=values[key] as? Int ?: fallback
    fun edit()=Editor(values)
    class Editor(private val target:MutableMap<String,Any>) {
        private val changes=mutableMapOf<String,Any?>(); private var clear=false
        fun clear()=apply{clear=true}
        fun putString(k:String,v:String)=apply{changes[k]=v}
        fun putLong(k:String,v:Long)=apply{changes[k]=v}
        fun putInt(k:String,v:Int)=apply{changes[k]=v}
        fun remove(k:String)=apply{changes[k]=null}
        fun apply(){if(clear)target.clear(); changes.forEach{(k,v)->if(v==null)target.remove(k) else target[k]=v}}
    }
}
