package org.json
// Compile-only API for unexercised bookmark/recent serializers.
// Any accidental execution fails the host test instead of simulating JSON.
class JSONObject(s:String?=null) {
    init { error("JSON outside checkpoint scope") }
    fun put(k:String,v:String):JSONObject=error("outside scope")
    fun optString(k:String):String=error("outside scope")
}
class JSONArray(s:String?=null) {
    init { error("JSON outside checkpoint scope") }
    fun put(v:JSONObject):JSONArray=error("outside scope")
    fun length():Int=error("outside scope")
    fun optJSONObject(i:Int):JSONObject?=error("outside scope")
}
