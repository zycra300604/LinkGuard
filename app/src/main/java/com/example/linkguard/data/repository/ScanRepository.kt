package com.example.linkguard.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.linkguard.R
import com.example.linkguard.data.model.ScanResult
import com.example.linkguard.utils.Resource
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

class ScanRepository(private val context: Context) {

    private companion object {
        const val REMOTE_TIMEOUT_MS = 8_000L
    }

    private val prefs: SharedPreferences =
        context.getSharedPreferences("linkguard_scans_prefs", Context.MODE_PRIVATE)

    private val firestore: FirebaseFirestore? by lazy {
        if (FirebaseApp.getApps(context).isNotEmpty()) FirebaseFirestore.getInstance() else null
    }

    suspend fun saveScan(scanResult: ScanResult): Resource<ScanResult> {
        val db = firestore
        val finalScanId = if (scanResult.scanId.isEmpty()) "scan_${System.currentTimeMillis()}" else scanResult.scanId
        val finalResult = scanResult.copy(scanId = finalScanId)

        // Selalu simpan salinan lokal dulu agar data tidak hilang walau jaringan bermasalah.
        saveToLocalPrefs(finalResult)

        if (db == null || finalResult.userId.isEmpty()) {
            return Resource.Error(context.getString(R.string.error_firebase_not_configured), finalResult)
        }

        return try {
            // set().await() bisa menggantung saat offline -> beri batas waktu.
            val done = withTimeoutOrNull(REMOTE_TIMEOUT_MS) {
                db.collection("users")
                    .document(finalResult.userId)
                    .collection("scans")
                    .document(finalScanId)
                    .set(finalResult)
                    .await()
                true
            }
            if (done == true) Resource.Success(finalResult)
            else Resource.Error(context.getString(R.string.msg_saved_offline), finalResult)
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: context.getString(R.string.error_save_failed), finalResult)
        }
    }

    fun getUserScans(userId: String): Flow<Resource<List<ScanResult>>> = callbackFlow {
        trySend(Resource.Loading())

        val db = firestore
        if (db != null && userId.isNotEmpty()) {
            val listener = db.collection("users")
                .document(userId)
                .collection("scans")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(Resource.Error(context.getString(R.string.error_load_failed), getLocalScans(userId)))
                        return@addSnapshotListener
                    }

                    val list = mutableListOf<ScanResult>()
                    if (snapshot != null) {
                        for (doc in snapshot.documents) {
                            val scan = doc.toObject(ScanResult::class.java)
                            if (scan != null) {
                                list.add(scan)
                            }
                        }
                    }
                    trySend(Resource.Success(list))
                }

            awaitClose { listener.remove() }
        } else {
            trySend(Resource.Error(context.getString(R.string.error_firebase_not_configured), getLocalScans(userId)))
            awaitClose { }
        }
    }

    suspend fun updateScanNote(userId: String, scanId: String, newNote: String): Resource<Boolean> {
        updateLocalNote(scanId, newNote)
        val db = firestore
        if (db != null && userId.isNotEmpty()) {
            try {
                withTimeoutOrNull(REMOTE_TIMEOUT_MS) {
                    db.collection("users").document(userId)
                        .collection("scans").document(scanId)
                        .update("note", newNote)
                        .await()
                }
            } catch (e: Exception) {
                return Resource.Error(e.localizedMessage ?: context.getString(R.string.error_save_failed))
            }
        }
        return Resource.Success(true)
    }

    suspend fun deleteScan(userId: String, scanId: String): Resource<Boolean> {
        deleteLocalScan(scanId)
        val db = firestore
        if (db != null && userId.isNotEmpty()) {
            try {
                withTimeoutOrNull(REMOTE_TIMEOUT_MS) {
                    db.collection("users").document(userId)
                        .collection("scans").document(scanId)
                        .delete()
                        .await()
                }
            } catch (e: Exception) {
                return Resource.Error(e.localizedMessage ?: context.getString(R.string.error_save_failed))
            }
        }
        return Resource.Success(true)
    }

    private fun getLocalScans(userId: String): List<ScanResult> {
        val jsonString = prefs.getString("scans_list", "[]") ?: "[]"
        val list = mutableListOf<ScanResult>()
        try {
            val array = JSONArray(jsonString)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val indicatorsJson = obj.optJSONArray("indicators")
                val indicatorsList = mutableListOf<String>()
                if (indicatorsJson != null) {
                    for (j in 0 until indicatorsJson.length()) {
                        indicatorsList.add(indicatorsJson.getString(j))
                    }
                }

                val item = ScanResult(
                    scanId = obj.getString("scanId"),
                    userId = obj.optString("userId", userId),
                    url = obj.getString("url"),
                    domain = obj.getString("domain"),
                    riskScore = obj.getInt("riskScore"),
                    riskLevel = obj.getString("riskLevel"),
                    indicators = indicatorsList,
                    note = obj.optString("note", ""),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                )
                if (userId.isEmpty() || item.userId == userId) {
                    list.add(item)
                }
            }
        } catch (_: Exception) { }

        list.sortByDescending { it.createdAt }
        return list
    }

    private fun saveToLocalPrefs(scan: ScanResult) {
        val current = getLocalScans(scan.userId).toMutableList()
        current.removeAll { it.scanId == scan.scanId }
        current.add(0, scan)
        writeLocalList(current)
    }

    private fun updateLocalNote(scanId: String, newNote: String) {
        val current = getLocalScans("").toMutableList()
        val index = current.indexOfFirst { it.scanId == scanId }
        if (index != -1) {
            val updated = current[index].copy(note = newNote)
            current[index] = updated
            writeLocalList(current)
        }
    }

    private fun deleteLocalScan(scanId: String) {
        val current = getLocalScans("").toMutableList()
        current.removeAll { it.scanId == scanId }
        writeLocalList(current)
    }

    private fun writeLocalList(list: List<ScanResult>) {
        val array = JSONArray()
        for (item in list) {
            val obj = JSONObject().apply {
                put("scanId", item.scanId)
                put("userId", item.userId)
                put("url", item.url)
                put("domain", item.domain)
                put("riskScore", item.riskScore)
                put("riskLevel", item.riskLevel)
                put("note", item.note)
                put("createdAt", item.createdAt)

                val indArray = JSONArray()
                item.indicators.forEach { indArray.put(it) }
                put("indicators", indArray)
            }
            array.put(obj)
        }
        prefs.edit().putString("scans_list", array.toString()).apply()
    }
}