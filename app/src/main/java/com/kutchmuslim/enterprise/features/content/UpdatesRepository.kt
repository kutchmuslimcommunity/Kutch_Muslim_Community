package com.kutchmuslim.enterprise.features.content

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.kutchmuslim.enterprise.features.shared.FirestorePages

/** Firestore query construction kept out of the Compose screen and its visual UI. */
internal object UpdatesRepository {
    fun pages(type: String): FirestorePages = FirestorePages {
        var query: Query = FirebaseFirestore.getInstance()
            .collection("news").whereEqualTo("status", "Approved")
        if (type != "all") query = query.whereEqualTo("type", type)
        query.orderBy("timestamp", Query.Direction.DESCENDING)
    }
}
