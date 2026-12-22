package com.example.data.firebase

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

enum class FirestoreOperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE,
}

object FirestoreErrorHandler {
    private const val TAG = "TradeIncFirestore"

    fun handleFirestoreError(
        error: Throwable,
        operation: FirestoreOperationType,
        path: String,
    ): String {
        if (error is CancellationException) throw error
        val user = Firebase.auth.currentUser
        val code = (error as? FirebaseFirestoreException)?.code?.name ?: error::class.simpleName.orEmpty()
        val payload = JSONObject().apply {
            put("operation", operation.name)
            put("path", path)
            put("code", code)
            put("message", error.message ?: "Unknown Firestore error")
            put("authenticated", user != null)
            put("uid", user?.uid ?: JSONObject.NULL)
        }
        Log.e(TAG, payload.toString(), error)
        return when ((error as? FirebaseFirestoreException)?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Access denied while syncing $path. Please sign in again."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Cloud database temporarily unavailable. Retrying automatically."
            FirebaseFirestoreException.Code.INVALID_ARGUMENT ->
                "Invalid trade or risk rule parameters rejected by server."
            else -> error.message ?: "Unexpected cloud sync error ($code)."
        }
    }
}
