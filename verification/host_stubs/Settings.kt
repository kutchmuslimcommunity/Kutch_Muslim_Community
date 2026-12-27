package android.provider
object Settings { object Global { var boot=1; fun getInt(resolver:Any,key:String,default:Int)=boot } }
