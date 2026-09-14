package com.schedule.assistant.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schedule.assistant.data.repository.ShiftRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val shiftRepository: ShiftRepository
) : ViewModel() {

    fun clearAllShifts() = viewModelScope.launch { shiftRepository.clearAll() }
}
