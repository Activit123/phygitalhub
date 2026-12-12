package ro.rorosoftware.phygitalhub.tenancy;

/** Modulele pe care un tenant le poate activa. Fiecare va fi un pachet separat în backend. */
public enum PlatformModule {
    /** Monede, puncte, recompense (preluat conceptual din Barlog loyalty). */
    LOYALTY,
    /** XP, niveluri, quest-uri, insigne, clasamente, turnee. */
    GAMIFICATION,
    /** Meniu și comenzi din aplicație. */
    MENU_ORDERS,
    /** Recomandări cross-sell generate de AI din telemetrie. */
    AI_RECOMMENDATIONS,
    /** Mese smart cu RFID/NFC (ESP32 + MQTT). */
    SMART_TABLES,
    /** Lockere automate Click and Collect cu cod QR. */
    SMART_LOCKERS,
    /** Sesiuni VR plătite din portofelul digital. */
    XR,
    /** Controller pentru senzorii din escape room. */
    ESCAPE_ROOM
}
