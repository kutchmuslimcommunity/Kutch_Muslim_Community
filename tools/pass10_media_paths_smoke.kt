package com.kutchmuslim.enterprise.features.profile

fun main() {
    val uid = "firebase-user-123"
    val cv = "specialized_profiles/$uid/career/resume_95c44e90-7157-4629-b4b7-b482fdace893.pdf"
    val photo = "specialized_photos/$uid/photo_95c44e90-7157-4629-b4b7-b482fdace893.jpg"
    check(SpecializedMediaPaths.cv(uid, cv))
    check(SpecializedMediaPaths.photo(uid, photo))
    check(!SpecializedMediaPaths.cv(uid, photo))
    check(!SpecializedMediaPaths.photo(uid, cv))
    check(!SpecializedMediaPaths.cv("another-user", cv))
    check(!SpecializedMediaPaths.photo("another-user", photo))
    check(!SpecializedMediaPaths.cv(uid, "https://example.com/file.pdf"))
    check(!SpecializedMediaPaths.photo(uid, "specialized_photos/$uid/../photo_a.jpg"))
    check(!SpecializedMediaPaths.photo(uid, "specialized_photos/$uid/photo_a.jpg?token=abc"))
    check(!SpecializedMediaPaths.cv(uid, "specialized_profiles/$uid/career/resume_.pdf"))
    println("Pass 10: 10 private media path checks passed")
}
