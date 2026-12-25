package com.kael.notenapp.storage

import com.kael.notenapp.model.AppData
import com.google.gson.JsonElement
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Test

class GradeStoreMigrationTest {

    private val gson = Gson()

    private fun callMigrate(data: AppData, raw: String) {
        val element = gson.fromJson(raw, JsonElement::class.java)
        val m = GradeStore::class.java.getDeclaredMethod("migrateEntryWeights", AppData::class.java, JsonElement::class.java)
        m.isAccessible = true
        m.invoke(GradeStore, data, element)
    }

    @Test
    fun missingWeightPercent_defaultsToHalf() {
        val raw = """{"entries":[{"id":"1","subjectId":"s","type":"WRITTEN","value":12.0,"halfYear":"H1","timestamp":0}]}"""
        val data = gson.fromJson(raw, AppData::class.java)
        callMigrate(data, raw)
        assertEquals(0.5, data.entries[0].weightPercent, 1e-9)
    }

    @Test
    fun allZeroGroup_fixedToHalf() {
        val raw = """{"entries":[
            {"id":"1","subjectId":"s","type":"WRITTEN","value":14.0,"halfYear":"H2","timestamp":0,"weightPercent":0.0},
            {"id":"2","subjectId":"s","type":"WRITTEN","value":10.0,"halfYear":"H2","timestamp":1,"weightPercent":0.0}]}"""
        val data = gson.fromJson(raw, AppData::class.java)
        callMigrate(data, raw)
        assertEquals(0.5, data.entries[0].weightPercent, 1e-9)
        assertEquals(0.5, data.entries[1].weightPercent, 1e-9)
    }

    @Test
    fun mixedGroup_untouched() {
        val raw = """{"entries":[
            {"id":"1","subjectId":"s","type":"WRITTEN","value":14.0,"halfYear":"H2","timestamp":0,"weightPercent":0.0},
            {"id":"2","subjectId":"s","type":"WRITTEN","value":10.0,"halfYear":"H2","timestamp":1,"weightPercent":1.0}]}"""
        val data = gson.fromJson(raw, AppData::class.java)
        callMigrate(data, raw)
        assertEquals(0.0, data.entries[0].weightPercent, 1e-9)
        assertEquals(1.0, data.entries[1].weightPercent, 1e-9)
    }

    @Test
    fun legacyMixedGroup_resetToHalf() {
        val raw = """{"entries":[
            {"id":"1","subjectId":"s","type":"WRITTEN","value":14.0,"halfYear":"H2","timestamp":0,"weightPercent":0.0},
            {"id":"2","subjectId":"s","type":"WRITTEN","value":10.0,"halfYear":"H2","timestamp":1,"weightPercent":0.5}]}"""
        val data = gson.fromJson(raw, AppData::class.java)
        callMigrate(data, raw)
        assertEquals(0.5, data.entries[0].weightPercent, 1e-9)
        assertEquals(0.5, data.entries[1].weightPercent, 1e-9)
    }
}