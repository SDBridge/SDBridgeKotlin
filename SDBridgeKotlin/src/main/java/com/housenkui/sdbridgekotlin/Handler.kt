package com.housenkui.sdbridgekotlin

fun interface Handler {
    fun handler(map: HashMap<String, Any>?, callback: Callback)
}
