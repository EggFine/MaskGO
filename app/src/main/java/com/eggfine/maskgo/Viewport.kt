package com.eggfine.maskgo

/** Normalized coordinates so drawing and hit testing share the same projection. */
class Viewport(center: Point, zoom: Int) {
    private val width = 360.0 / zoom
    private val height = 180.0 / zoom
    private val left = (center.lon - width / 2).coerceIn(-180.0, 180.0 - width)
    private val top = (center.lat + height / 2).coerceIn(-90.0 + height, 90.0)
    fun x(lon: Double) = ((lon - left) / width).toFloat()
    fun y(lat: Double) = ((top - lat) / height).toFloat()
    fun point(x: Float, y: Float) = Point(
        (top - y.coerceIn(0f, 1f) * height).coerceIn(-90.0, 90.0),
        (left + x.coerceIn(0f, 1f) * width).coerceIn(-180.0, 180.0),
    )
}
