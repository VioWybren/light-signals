package nodomain.greensnowapps.lightsignals.model

import com.google.android.gms.wearable.DataMap
import nodomain.greensnowapps.lightsignals.core.signal.SignalColorPalette
import nodomain.greensnowapps.lightsignals.core.sync.ControlStateWire
import nodomain.greensnowapps.lightsignals.DEFAULT_COLOR_PROGRESS

/**
 * Stable legacy DataItem path shared by the phone decoder and watch publisher.
 */
internal const val CONTROL_STATE_PATH = ControlStateWire.PATH

/**
 * Decodes a legacy watch DataMap with typed defaults and bounded numeric selections.
 *
 * Interprets both colour encodings without applying the snapshot. The transport decides when
 * legacy updates may be received; this decoder does not check a sender, session or timestamp.
 * SOS/Blink precedence belongs to the control repository. A decoded torch flag is a request,
 * not confirmation that hardware is running.
 *
 * @param data Legacy watch DataMap; missing typed fields use defaults and numeric selections
 *     are bounded before the snapshot is returned.
 * @return The phone control snapshot represented by the payload.
 */
internal fun decodeControlState(data: DataMap): PhoneControlState = PhoneControlState(
    blinkEnabled = data.getBoolean(ControlStateWire.BLINK_ENABLED, false),
    sosEnabled = data.getBoolean(ControlStateWire.SOS_ENABLED, false),
    frequency = data.getLong(ControlStateWire.FREQUENCY, 500L),
    color = SignalColorPalette.decodeProgress(
        legacy = data.getFloat(ControlStateWire.COLOR, DEFAULT_COLOR_PROGRESS),
        extended = data.getFloat(ControlStateWire.EXTENDED_COLOR_PROGRESS, Float.NaN),
    ),
    torchOn = data.getBoolean(ControlStateWire.TORCH_ON, false),
    activeSound = data.getInt(ControlStateWire.ACTIVE_SOUND, 0),
    screenIndex = data.getInt(ControlStateWire.SCREEN_INDEX, 0),
    activeColorButton = data.getInt(ControlStateWire.ACTIVE_COLOR_BUTTON, 0)
).validated()
