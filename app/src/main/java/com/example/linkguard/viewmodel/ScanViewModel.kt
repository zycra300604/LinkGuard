package com.example.linkguard.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.linkguard.analyzer.AnalysisOutput
import com.example.linkguard.analyzer.UrlAnalyzer
import com.example.linkguard.data.model.ScanResult
import com.example.linkguard.data.repository.ScanRepository
import com.example.linkguard.utils.Resource
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class ScanViewModel(private val repository: ScanRepository) : ViewModel() {

    private val _analysisOutput = MutableLiveData<AnalysisOutput>()
    val analysisOutput: LiveData<AnalysisOutput> = _analysisOutput

    private val _saveResult = MutableLiveData<Resource<ScanResult>>()
    val saveResult: LiveData<Resource<ScanResult>> = _saveResult

    private val _userScans = MutableLiveData<Resource<List<ScanResult>>>()
    val userScans: LiveData<Resource<List<ScanResult>>> = _userScans

    private val _actionStatus = MutableLiveData<Resource<Boolean>>()
    val actionStatus: LiveData<Resource<Boolean>> = _actionStatus

    fun analyzeUrl(url: String) {
        val result = UrlAnalyzer.analyze(url)
        _analysisOutput.value = result
    }

    fun saveScan(scanResult: ScanResult) {
        _saveResult.value = Resource.Loading()
        viewModelScope.launch {
            _saveResult.value = repository.saveScan(scanResult)
        }
    }

    // Batalkan listener lama agar tidak menumpuk setiap kali fetch dipanggil (onResume, dll.)
    private var scansJob: Job? = null

    fun fetchUserScans(userId: String) {
        scansJob?.cancel()
        scansJob = viewModelScope.launch {
            repository.getUserScans(userId).collect {
                _userScans.value = it
            }
        }
    }

    fun updateNote(userId: String, scanId: String, newNote: String) {
        _actionStatus.value = Resource.Loading()
        viewModelScope.launch {
            _actionStatus.value = repository.updateScanNote(userId, scanId, newNote)
        }
    }

    fun deleteScan(userId: String, scanId: String) {
        _actionStatus.value = Resource.Loading()
        viewModelScope.launch {
            _actionStatus.value = repository.deleteScan(userId, scanId)
        }
    }
}