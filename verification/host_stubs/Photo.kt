package com.kutchmuslim.enterprise.features.shared
object DirectoryPhotoWork { fun hash(value:String)=java.security.MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString(""){"%02x".format(it)} }
