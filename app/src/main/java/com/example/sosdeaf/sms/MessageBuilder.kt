package com.example.sosdeaf.sms

object MessageBuilder {
    fun mapsLink(latitude: Double, longitude: Double) = "https://maps.google.com/?q=${latitude},${longitude}"
    fun build(message: String, latitude: Double, longitude: Double) = "${message.trim()}\n${mapsLink(latitude, longitude)}"
    fun buildWithAddress(message: String, address: String, latitude: Double, longitude: Double) = "${message.trim()}\n${address.trim()}\n${mapsLink(latitude, longitude)}"
}
