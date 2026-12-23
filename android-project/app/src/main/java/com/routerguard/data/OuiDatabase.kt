package com.routerguard.data

/**
 * Offline bundled MAC OUI vendor lookup table (zero network lookups).
 * Covers major smartphones, laptops, routers, and smart home devices in MENA/global homes.
 */
object OuiDatabase {
    private val prefixToVendor = mapOf(
        // Apple
        "00:1C:B3" to "Apple", "04:0C:CE" to "Apple", "18:AF:61" to "Apple",
        "28:CF:E9" to "Apple", "3C:06:30" to "Apple", "40:A6:D9" to "Apple",
        "58:55:CA" to "Apple", "60:F8:1D" to "Apple", "70:56:81" to "Apple",
        "84:38:35" to "Apple", "A4:83:E7" to "Apple", "BC:52:B7" to "Apple",
        "D0:25:98" to "Apple", "F0:18:98" to "Apple", "F8:FF:C2" to "Apple",

        // Samsung
        "00:1A:8A" to "Samsung", "10:1D:C0" to "Samsung", "24:4B:81" to "Samsung",
        "34:23:BA" to "Samsung", "48:44:F7" to "Samsung", "5C:3C:27" to "Samsung",
        "78:47:1D" to "Samsung", "8C:71:F8" to "Samsung", "A0:CC:2B" to "Samsung",
        "B4:EF:39" to "Samsung", "C8:BA:94" to "Samsung", "D0:22:BE" to "Samsung",
        "E4:58:E7" to "Samsung", "F4:09:D8" to "Samsung",

        // Xiaomi / Redmi / Poco
        "0C:1D:AF" to "Xiaomi", "14:F6:5A" to "Xiaomi", "28:6C:07" to "Xiaomi",
        "34:CE:00" to "Xiaomi", "50:64:2B" to "Xiaomi", "64:09:80" to "Xiaomi",
        "74:23:44" to "Xiaomi", "8C:BE:BE" to "Xiaomi", "9C:99:A0" to "Xiaomi",
        "B0:E2:35" to "Xiaomi", "C4:0B:CB" to "Xiaomi", "F8:A4:5F" to "Xiaomi",

        // Oppo
        "04:1B:6D" to "Oppo", "1C:77:F6" to "Oppo", "2C:5B:B8" to "Oppo",
        "44:04:44" to "Oppo", "68:3E:34" to "Oppo", "88:B4:A6" to "Oppo",
        "A4:3B:FA" to "Oppo", "BC:3A:EA" to "Oppo", "E8:BB:A8" to "Oppo",

        // Huawei / Honor
        "00:E0:FC" to "Huawei", "0C:37:DC" to "Huawei", "20:0B:C7" to "Huawei",
        "34:6B:D3" to "Huawei", "48:46:FB" to "Huawei", "5C:C3:07" to "Huawei",
        "70:72:3C" to "Huawei", "88:CE:FA" to "Huawei", "AC:E2:15" to "Huawei",
        "C8:D1:5E" to "Huawei", "E0:24:7F" to "Huawei", "F4:C7:14" to "Huawei",

        // Realme
        "28:39:5E" to "Realme", "4C:49:E3" to "Realme", "6C:8D:C1" to "Realme",
        "94:87:E0" to "Realme", "C0:EE:FB" to "Realme",

        // Infinix / Tecno (Transsion)
        "10:C5:95" to "Infinix", "38:6E:A2" to "Infinix", "54:25:EA" to "Infinix",
        "7C:B2:7D" to "Infinix", "A8:2B:B9" to "Infinix", "D4:97:0B" to "Infinix",

        // TP-Link
        "14:CC:20" to "TP-Link", "30:B5:C2" to "TP-Link", "50:C7:BF" to "TP-Link",
        "60:E3:27" to "TP-Link", "98:DA:C4" to "TP-Link", "B0:BE:76" to "TP-Link",
        "C0:06:C3" to "TP-Link", "F4:F2:6D" to "TP-Link",

        // Consoles, PCs & Smart TVs
        "00:D9:D1" to "Sony PlayStation", "28:0D:FC" to "Sony PlayStation",
        "70:9E:29" to "Sony PlayStation", "F8:46:1C" to "Sony",
        "00:1B:21" to "Intel", "3C:F8:62" to "Intel", "A4:C4:94" to "Intel",
        "18:DB:F2" to "Dell", "D4:BE:D9" to "Dell",
        "3C:52:82" to "HP", "94:57:A5" to "HP",
        "54:EE:75" to "Lenovo", "98:FA:9B" to "Lenovo",
        "10:F1:F2" to "LG Electronics", "A8:23:FE" to "LG Electronics",
        "24:0A:C4" to "Espressif IoT", "30:AE:A4" to "Espressif IoT",
        "3C:5A:B4" to "Google", "54:60:09" to "Google",
    )

    fun lookupVendor(mac: String): String {
        val clean = mac.trim().uppercase().replace("-", ":")
        if (clean.length < 8) return "Unknown"
        val oui = clean.substring(0, 8)
        prefixToVendor[oui]?.let { return it }

        // Check locally-administered (randomized) MAC bit (bit 1 of first octet)
        val firstByte = clean.substring(0, 2).toIntOrNull(16)
        if (firstByte != null && (firstByte and 0x02) != 0) {
            return "Private MAC"
        }
        return "Unknown"
    }

    fun inferCategory(hostname: String, vendor: String): com.routerguard.model.DeviceCategory {
        val text = "${hostname.lowercase()} ${vendor.lowercase()}"
        return when {
            text.contains("ps5") || text.contains("ps4") || text.contains("playstation") || text.contains("xbox") || text.contains("nintendo") ->
                com.routerguard.model.DeviceCategory.CONSOLE
            text.contains("ipad") || text.contains("matepad") || text.contains("tab") || text.contains("tablet") ->
                com.routerguard.model.DeviceCategory.TABLET
            text.contains("tv") || text.contains("bravia") || text.contains("webos") || text.contains("chromecast") || text.contains("appletv") ->
                com.routerguard.model.DeviceCategory.TV
            text.contains("macbook") || text.contains("desktop") || text.contains("laptop") || text.contains("thinkpad") || text.contains("dell") || text.contains("hp") || text.contains("lenovo") || text.contains("intel") ->
                com.routerguard.model.DeviceCategory.LAPTOP
            text.contains("tapo") || text.contains("plug") || text.contains("esp") || text.contains("camera") || text.contains("tp-link") || text.contains("smart") ->
                com.routerguard.model.DeviceCategory.IOT
            text.contains("iphone") || text.contains("galaxy") || text.contains("redmi") || text.contains("xiaomi") || text.contains("oppo") || text.contains("realme") || text.contains("infinix") || text.contains("phone") || text.contains("android") || text.contains("pixel") || text.contains("samsung") || text.contains("apple") || text.contains("huawei") ->
                com.routerguard.model.DeviceCategory.PHONE
            else -> com.routerguard.model.DeviceCategory.UNKNOWN
        }
    }
}
