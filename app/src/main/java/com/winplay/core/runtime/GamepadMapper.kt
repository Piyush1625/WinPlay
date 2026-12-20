package com.winplay.core.runtime

import android.content.Context
import android.hardware.input.InputManager
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.winplay.sdk.WinPlayGamepadProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class VirtualKeyEvent(
    val domKey: String,
    val legacyKeyCode: Int,
    val isDown: Boolean
)

data class ConnectedControllerInfo(
    val deviceId: Int,
    val name: String,
    val vendorId: Int,
    val productId: Int
)

/**
 * Pure-JVM testable physical gamepad & analog stick processor.
 *
 * Solves two common Android game-controller bugs:
 * 1. **Analog Stick Drift Flooding:** Tracks active directional states and only emits edge-triggered
 *    key-down / key-up transitions when an axis crosses `[profile.analogDeadzone]`.
 * 2. **Dual D-Pad Delivery:** Xbox/PlayStation/Switch controllers send D-Pad inputs either as
 *    `KeyEvent.KEYCODE_DPAD_*` OR as `MotionEvent.AXIS_HAT_X/Y` — both are unified cleanly here.
 */
class GamepadEventProcessor(
    private var profile: WinPlayGamepadProfile
) {
    private val activeDirections = mutableSetOf<String>()

    fun updateProfile(newProfile: WinPlayGamepadProfile) {
        profile = newProfile
    }

    fun processKeyCode(androidKeyCode: Int, isDown: Boolean): List<VirtualKeyEvent> {
        val binding = profile.bindings.firstOrNull { it.androidKeyCode == androidKeyCode } ?: return emptyList()
        return listOf(
            VirtualKeyEvent(
                domKey = binding.domKey,
                legacyKeyCode = binding.legacyKeyCode,
                isDown = isDown
            )
        )
    }

    /**
     * Evaluates left-stick (`axisX`, `axisY`) and D-pad hat (`hatX`, `hatY`) values
     * and returns ONLY state-change (edge-triggered) directional key events.
     */
    fun processAxes(
        axisX: Float,
        axisY: Float,
        hatX: Float,
        hatY: Float
    ): List<VirtualKeyEvent> {
        val deadzone = profile.analogDeadzone.coerceIn(0.05f, 0.85f)
        val effX = when {
            kotlin.math.abs(hatX) > 0.5f -> hatX
            profile.mapLeftStickToArrows && kotlin.math.abs(axisX) >= deadzone -> axisX
            else -> 0f
        }
        val effY = when {
            kotlin.math.abs(hatY) > 0.5f -> hatY
            profile.mapLeftStickToArrows && kotlin.math.abs(axisY) >= deadzone -> axisY
            else -> 0f
        }

        val desired = linkedSetOf<String>()
        if (effX < -0.5f || (profile.mapLeftStickToArrows && effX <= -deadzone)) desired.add("ArrowLeft")
        if (effX > 0.5f || (profile.mapLeftStickToArrows && effX >= deadzone)) desired.add("ArrowRight")
        if (effY < -0.5f || (profile.mapLeftStickToArrows && effY <= -deadzone)) desired.add("ArrowUp")
        if (effY > 0.5f || (profile.mapLeftStickToArrows && effY >= deadzone)) desired.add("ArrowDown")

        val events = mutableListOf<VirtualKeyEvent>()
        // Release directions no longer held
        val toRelease = activeDirections.filter { it !in desired }
        for (dir in toRelease) {
            activeDirections.remove(dir)
            events.add(VirtualKeyEvent(dir, directionKeyCode(dir), isDown = false))
        }
        // Press newly active directions
        val toPress = desired.filter { it !in activeDirections }
        for (dir in toPress) {
            activeDirections.add(dir)
            events.add(VirtualKeyEvent(dir, directionKeyCode(dir), isDown = true))
        }
        return events
    }

    fun processAndroidKeyEvent(event: KeyEvent): List<VirtualKeyEvent> {
        if (!isGamepadSource(event.source)) return emptyList()
        if (event.repeatCount > 0 && event.action == KeyEvent.ACTION_DOWN) return emptyList()
        val isDown = when (event.action) {
            KeyEvent.ACTION_DOWN -> true
            KeyEvent.ACTION_UP -> false
            else -> return emptyList()
        }
        return processKeyCode(event.keyCode, isDown)
    }

    fun processAndroidMotionEvent(event: MotionEvent): List<VirtualKeyEvent> {
        if ((event.source and InputDevice.SOURCE_JOYSTICK) != InputDevice.SOURCE_JOYSTICK &&
            (event.source and InputDevice.SOURCE_GAMEPAD) != InputDevice.SOURCE_GAMEPAD
        ) {
            return emptyList()
        }
        if (event.action != MotionEvent.ACTION_MOVE) return emptyList()
        val axisX = event.getAxisValue(MotionEvent.AXIS_X)
        val axisY = event.getAxisValue(MotionEvent.AXIS_Y)
        val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
        return processAxes(axisX, axisY, hatX, hatY)
    }

    fun reset(): List<VirtualKeyEvent> {
        val released = activeDirections.map { VirtualKeyEvent(it, directionKeyCode(it), isDown = false) }
        activeDirections.clear()
        return released
    }

    private fun directionKeyCode(domKey: String): Int = when (domKey) {
        "ArrowLeft" -> 37
        "ArrowUp" -> 38
        "ArrowRight" -> 39
        "ArrowDown" -> 40
        else -> 0
    }

    companion object {
        fun isGamepadSource(source: Int): Boolean {
            return (source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
                (source and InputDevice.SOURCE_DPAD) == InputDevice.SOURCE_DPAD
        }

        fun keyCodeDisplayName(keyCode: Int): String = when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_A -> "A / Cross"
            KeyEvent.KEYCODE_BUTTON_B -> "B / Circle"
            KeyEvent.KEYCODE_BUTTON_X -> "X / Square"
            KeyEvent.KEYCODE_BUTTON_Y -> "Y / Triangle"
            KeyEvent.KEYCODE_BUTTON_L1 -> "L1 / LB"
            KeyEvent.KEYCODE_BUTTON_R1 -> "R1 / RB"
            KeyEvent.KEYCODE_BUTTON_L2 -> "L2 / LT"
            KeyEvent.KEYCODE_BUTTON_R2 -> "R2 / RT"
            KeyEvent.KEYCODE_BUTTON_START -> "Start / Options"
            KeyEvent.KEYCODE_BUTTON_SELECT -> "Select / Share"
            KeyEvent.KEYCODE_BUTTON_THUMBL -> "L3 (Left Stick)"
            KeyEvent.KEYCODE_BUTTON_THUMBR -> "R3 (Right Stick)"
            KeyEvent.KEYCODE_DPAD_UP -> "D-Pad Up"
            KeyEvent.KEYCODE_DPAD_DOWN -> "D-Pad Down"
            KeyEvent.KEYCODE_DPAD_LEFT -> "D-Pad Left"
            KeyEvent.KEYCODE_DPAD_RIGHT -> "D-Pad Right"
            else -> KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
        }
    }
}

/**
 * Dynamically monitors connected Bluetooth / USB Xbox, PlayStation, Switch, and HID gamepads
 * via Android's [InputManager], powering auto-hide of touch controls and Settings live testing.
 */
class ConnectedGamepadMonitor(context: Context) {
    private val inputManager = context.getSystemService(Context.INPUT_SERVICE) as InputManager
    private val _controllers = MutableStateFlow(queryConnectedControllers())
    val controllers: StateFlow<List<ConnectedControllerInfo>> = _controllers.asStateFlow()

    private val listener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = refresh()
        override fun onInputDeviceRemoved(deviceId: Int) = refresh()
        override fun onInputDeviceChanged(deviceId: Int) = refresh()
    }

    fun start() {
        refresh()
        inputManager.registerInputDeviceListener(listener, null)
    }

    fun stop() {
        runCatching { inputManager.unregisterInputDeviceListener(listener) }
    }

    fun refresh() {
        _controllers.value = queryConnectedControllers()
    }

    private fun queryConnectedControllers(): List<ConnectedControllerInfo> {
        val result = mutableListOf<ConnectedControllerInfo>()
        for (id in inputManager.inputDeviceIds) {
            val dev = inputManager.getInputDevice(id) ?: continue
            val sources = dev.sources
            val isController = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            if (isController && !dev.isVirtual) {
                result.add(
                    ConnectedControllerInfo(
                        deviceId = id,
                        name = dev.name ?: "Game Controller #$id",
                        vendorId = dev.vendorId,
                        productId = dev.productId
                    )
                )
            }
        }
        return result
    }
}
