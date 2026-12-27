package com.nuvi.staylynf.owner.ui.onboarding

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nuvi.staylynf.core.database.StayLynfDatabase
import com.nuvi.staylynf.core.database.entity.FloorEntity
import com.nuvi.staylynf.core.database.entity.PropertyEntity
import com.nuvi.staylynf.core.database.entity.RoomTypeEntity
import com.nuvi.staylynf.core.model.SyncState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

@Immutable
data class PropertySetupUiState(
    val propertyName: String = "",
    val cityAndLocality: String = "",
    val ownerUpiId: String = "",
    val electricityRateText: String = "9.50",
    val rentDueDay: Int = 5,
    val subMeterEnabled: Boolean = true,
    val nameError: String? = null,
    val cityError: String? = null,
    val isSaving: Boolean = false,
)

sealed interface PropertySetupEffect {
    data class PropertySaved(val propertyId: String) : PropertySetupEffect
}

class PropertySetupViewModel(
    private val database: StayLynfDatabase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PropertySetupUiState())
    val uiState: StateFlow<PropertySetupUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<PropertySetupEffect>()
    val effects: SharedFlow<PropertySetupEffect> = _effects.asSharedFlow()

    fun onPropertyNameChange(value: String) {
        _uiState.update { it.copy(propertyName = value, nameError = null) }
    }

    fun onCityChange(value: String) {
        _uiState.update { it.copy(cityAndLocality = value, cityError = null) }
    }

    fun onUpiIdChange(value: String) {
        _uiState.update { it.copy(ownerUpiId = value) }
    }

    fun onElectricityRateChange(value: String) {
        val filtered = value.filter { it.isDigit() || it == '.' }
        _uiState.update { it.copy(electricityRateText = filtered) }
    }

    fun onRentDueDayChange(day: Int) {
        _uiState.update { it.copy(rentDueDay = day) }
    }

    fun onSubMeterToggle(enabled: Boolean) {
        _uiState.update { it.copy(subMeterEnabled = enabled) }
    }

    fun onSaveClick() {
        val current = _uiState.value
        val nameErr = if (current.propertyName.trim().length < 2) "Enter your PG or hostel name" else null
        val cityErr = if (current.cityAndLocality.trim().length < 2) "Enter city & locality" else null

        if (nameErr != null || cityErr != null) {
            _uiState.update { it.copy(nameError = nameErr, cityError = cityErr) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val propertyId = UUID.randomUUID().toString()
            val rate = current.electricityRateText.toDoubleOrNull() ?: 9.5

            // Offline-first local write: persists Property + starter Floor 1 + 2 starter Room Types immediately
            val dao = database.propertyDao()
            dao.upsertProperty(
                PropertyEntity(
                    id = propertyId,
                    ownerId = "dev-owner-1",
                    name = current.propertyName.trim(),
                    address = current.cityAndLocality.trim(),
                    city = current.cityAndLocality.trim(),
                    upiId = current.ownerUpiId.trim().ifBlank { null },
                    electricityRatePerUnit = rate,
                    billingDay = current.rentDueDay,
                    syncState = SyncState.PENDING.name,
                ),
            )
            dao.upsertFloors(
                listOf(
                    FloorEntity(
                        id = UUID.randomUUID().toString(),
                        propertyId = propertyId,
                        name = "Floor 1",
                        sortOrder = 1,
                    ),
                ),
            )
            dao.upsertRoomTypes(
                listOf(
                    RoomTypeEntity(
                        id = UUID.randomUUID().toString(),
                        propertyId = propertyId,
                        name = "AC 2-Sharing",
                        defaultBedCapacity = 2,
                        defaultMonthlyRent = 9500.0,
                        amenitiesJson = """["AC","WIFI","ATTACHED_BATH"]""",
                        isDefault = true,
                    ),
                    RoomTypeEntity(
                        id = UUID.randomUUID().toString(),
                        propertyId = propertyId,
                        name = "Non-AC 3-Sharing",
                        defaultBedCapacity = 3,
                        defaultMonthlyRent = 7000.0,
                        amenitiesJson = """["WIFI"]""",
                        isDefault = false,
                    ),
                ),
            )

            _uiState.update { it.copy(isSaving = false) }
            _effects.emit(PropertySetupEffect.PropertySaved(propertyId))
        }
    }

    class Factory(private val database: StayLynfDatabase) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PropertySetupViewModel(database) as T
        }
    }
}
