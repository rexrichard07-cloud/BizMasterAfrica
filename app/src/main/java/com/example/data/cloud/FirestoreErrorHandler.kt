package com.example.data.cloud

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import org.json.JSONObject

enum class OperationType {
    CREATE, UPDATE, DELETE, LIST, GET, WRITE
}

data class FirestoreErrorInfo(
    val error: String,
    val operationType: OperationType,
    val path: String?,
    val userId: String?,
    val email: String?,
    val emailVerified: Boolean?,
    val isAnonymous: Boolean?,
    val code: String?
)

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?
): FirestoreErrorInfo {
    val user = runCatching { Firebase.auth.currentUser }.getOrNull()
    val code = (error as? FirebaseFirestoreException)?.code?.name
    val info = FirestoreErrorInfo(
        error = error.message ?: error.javaClass.simpleName,
        operationType = operationType,
        path = path,
        userId = user?.uid,
        email = user?.email,
        emailVerified = user?.isEmailVerified,
        isAnonymous = user?.isAnonymous,
        code = code
    )
    val json = JSONObject().apply {
        put("error", info.error)
        put("operationType", info.operationType.name)
        put("path", info.path ?: JSONObject.NULL)
        put("code", info.code ?: JSONObject.NULL)
        put("authInfo", JSONObject().apply {
            put("userId", info.userId ?: JSONObject.NULL)
            put("email", info.email ?: JSONObject.NULL)
            put("emailVerified", info.emailVerified ?: false)
            put("isAnonymous", info.isAnonymous ?: false)
        })
    }.toString()
    Log.e("FirestoreError", json, error)
    return info
}
