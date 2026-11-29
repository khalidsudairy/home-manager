package app.homemanager.data

import app.homemanager.data.json.AppJson
import app.homemanager.data.json.RecordJson
import app.homemanager.data.model.CashKind
import app.homemanager.data.model.CashTransaction
import app.homemanager.data.model.DocumentOwner
import app.homemanager.data.model.SalaryPayment
import app.homemanager.data.model.Staff
import app.homemanager.data.model.StaffDocument
import app.homemanager.data.model.StaffRole
import app.homemanager.data.model.StaffTask
import app.homemanager.data.model.StaffTaskKind
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordJsonTest {
    private fun obj(text: String): JsonObject = AppJson.parseToJsonElement(text).jsonObject

    private val webStaff = """
        {"id":"staff-driver","name":"Rahim Uddin","role":"driver","nationality":"Bangladesh","phone":"050 123 4567",
         "startDate":"2022-04-10","status":"active","propertyIds":["prop-home","prop-farm"],"mainPropertyId":"prop-home",
         "salaryLevels":[{"id":"sl-d1","effectiveMonth":"2022-04","amount":1800,"futureField":"keep me"}],
         "iqama":{"number":"2451","expiry":"2026-12-20","renewalFees":[650]},
         "contract":{"start":"2024-04-09","end":"2026-04-08","extensions":[]},
         "hue":0,"photoPath":"abc/def.jpg"}
    """.trimIndent()

    @Test fun decodesWebJson() {
        val s = RecordJson.decodeOrNull(Staff.serializer(), obj(webStaff))
        assertNotNull(s)
        assertEquals(StaffRole.driver, s?.role)
        assertEquals(1800.0, s?.salaryLevels?.first()?.amount ?: 0.0, 0.0)
        assertEquals("2026-12-20", s?.iqama?.expiry)
    }

    @Test fun wholeNumbersHaveNoDecimalPoint() {
        val json = RecordJson.encode(SalaryPayment.serializer(), SalaryPayment("p", "s", "2026-11", 2300.0, "2026-11-28"))
        assertEquals("2300", json["amount"].toString())
        val half = RecordJson.encode(SalaryPayment.serializer(), SalaryPayment("p", "s", "2026-11", 96.5, "2026-11-28"))
        assertEquals("96.5", half["amount"].toString())
    }

    @Test fun missingOptionalsStayMissing() {
        val json = RecordJson.encode(Staff.serializer(), Staff(id = "x", startDate = "2026-01-01"))
        assertFalse(json.containsKey("phone"))
        assertFalse(json.containsKey("iqama"))
        assertTrue(json.containsKey("propertyIds"))
    }

    @Test fun unknownFieldsSurviveAnEdit() {
        val raw = obj(webStaff)
        val staff = RecordJson.decodeOrNull(Staff.serializer(), raw) ?: error("decode")
        val edited = staff.copy(name = "Rahim U.", phone = null)
        val merged = RecordJson.mergePreservingUnknown(raw, RecordJson.encode(Staff.serializer(), edited), Staff.serializer().descriptor)

        assertEquals("Rahim U.", merged["name"]?.jsonPrimitive?.content)
        // Top-level unknown field kept.
        assertEquals("abc/def.jpg", merged["photoPath"]?.jsonPrimitive?.content)
        // A known field that was cleared is dropped, not resurrected from the old JSON.
        assertNull(merged["phone"])
        // Nested unknown field kept.
        assertEquals("[650]", merged["iqama"]?.jsonObject?.get("renewalFees").toString())
        // Unknown field inside a list item with the same id kept.
        val level = merged["salaryLevels"]?.jsonArray?.first()?.jsonObject
        assertEquals(JsonPrimitive("keep me"), level?.get("futureField"))
    }

    @Test fun unknownEnumValueIsUnreadableNotCrash() {
        val raw = obj("""{"id":"t","staffId":"s","propertyId":"p","title":"x","repeat":"daily","active":true,"kind":"futureKind"}""")
        assertNull(RecordJson.decodeOrNull(StaffTask.serializer(), raw))
        val ok = obj("""{"id":"t","staffId":"s","propertyId":"p","title":"x","repeat":"daily","active":true,"kind":"stockCheck"}""")
        assertEquals(StaffTaskKind.stockCheck, RecordJson.decodeOrNull(StaffTask.serializer(), ok)?.kind)
    }

    @Test fun cashReturnUsesTheContractName() {
        val json = RecordJson.encode(CashTransaction.serializer(), CashTransaction("c", "s", "2026-11-01", 50.0, CashKind.returned))
        assertEquals("return", json["kind"]?.jsonPrimitive?.content)
    }

    @Test fun legacyDocumentWithStaffIdOnly() {
        val raw = obj("""{"id":"d","staffId":"staff-1","name":"Passport","type":"passport","addedOn":"2026-01-01"}""")
        val doc = RecordJson.decodeOrNull(StaffDocument.serializer(), raw) ?: error("decode")
        assertEquals(DocumentOwner.staff, doc.ownerType)
        assertTrue(doc.belongsToStaff("staff-1"))
    }
}
