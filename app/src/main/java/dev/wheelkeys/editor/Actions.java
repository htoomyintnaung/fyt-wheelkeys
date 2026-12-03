package dev.wheelkeys.editor;

public final class Actions {
    private Actions() {}
    public static final String[] NAMES = {
        "Power", "Navigation", "Cycle sources", "Skip song", "Next / alternate track",
        "Home", "Back", "Volume up", "Volume down", "Menu / Home", "All apps", "Eject",
        "Mute", "Voice assistant", "Dim display", "Recent apps", "Play / pause", "Camera",
        "Phone", "Tone up", "Tone down", "Radio band", "DVD", "360 camera", "Radio",
        "Black screen", "Hang up", "Fast forward", "Rewind", "Enter", "Scroll left",
        "Scroll right", "Left", "Right", "Up", "Down", "Play", "Pause", "Equalizer",
        "Search", "Digit 1", "Digit 2", "Digit 3", "Digit 4", "Digit 5", "Digit 6",
        "Digit 7", "Digit 8", "Digit 9", "Digit 0", "Number X", "Number J", "TV", "AUX",
        "Music player", "Car settings", "Time settings", "Calibration", "System info",
        "DVR", "Car USB", "Car radio", "Climate panel", "CANbus app", "Radio scan",
        "Repeat", "Random", "Radio seek up", "Radio seek down", "Standby",
        "Display (no handler)", "Brightness down", "Brightness up", "Audio settings",
        "FM", "AM", "Bluetooth music", "Number C", "Traffic announcements", "Android settings",
        "Context left / previous", "Context right / next", "Context enter", "MCU power toggle",
        "360 view · key 591", "360 view · key 595", "360 view · key 596", "360 view · key 592"
    };
    public static String name(int id) { return id == -1 ? "Original action" : NAMES[id]; }
    public static String note(int id) {
        if (id == -1) return "Keep this input's original firmware action. This does not disable the button.";
        if (id == 3) return "Confirmed to skip songs on your head unit. The firmware calls this Previous; your device behaves differently.";
        if (id == 4) return "Firmware Next action. You reported no response on your head unit. Track direction depends on device settings.";
        if (id == 26) return "Destination 26 means Hang up. Your physical skip button sends INPUT 26; assign it action 3 to skip songs.";
        if (id >= 84) return "A 360-camera view command. These are CAN action IDs, not Android media keycodes.";
        if (id == 70) return "The inspected firmware has an empty handler for this action.";
        if (id >= 80) return "Behavior depends on the active app and the head unit's controller settings.";
        return "CAN action " + id + ". Actual behavior can depend on the active media source and vehicle profile.";
    }
    public static String source(int id) {
        if (id == 2) return "Joker";
        if (id == 26) return "Steering skip";
        return "Input " + id;
    }
}
