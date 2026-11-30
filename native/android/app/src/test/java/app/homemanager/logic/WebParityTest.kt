package app.homemanager.logic

import app.homemanager.data.json.AppJson
import app.homemanager.data.json.RecordJson
import app.homemanager.data.model.Expense
import app.homemanager.data.model.ReceiptQR
import app.homemanager.data.seed.Seed
import app.homemanager.data.store.AppData
import app.homemanager.data.store.Coll
import app.homemanager.data.store.Collections
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/**
 * Compares the Kotlin ports with the web app's own code. The expected values come from running
 * src/lib and src/data/seed.ts with Node (tools/web-expected/generate.mjs → web-expected.json).
 */
class WebParityTest {
    private val web: JsonObject = AppJson.parseToJsonElement(
        javaClass.getResourceAsStream("/web-expected.json")?.bufferedReader()?.readText() ?: error("web-expected.json missing"),
    ).jsonObject
    private val today = web.str("today")
    private val data: AppData = Seed.build(LocalDate.parse(today), Instant.parse(web.str("now")))

    private fun JsonObject.str(k: String) = getValue(k).jsonPrimitive.content
    private fun JsonElement.num(): Double? = (this as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull
    private fun JsonObject.arr(k: String) = getValue(k).jsonArray
    private fun JsonElement.strOrNull(): String? = if (this is JsonNull) null else jsonPrimitive.content

    /** JSON equality where 2500 and 2500.0 are the same number. */
    private fun same(a: JsonElement, b: JsonElement, path: String) {
        when {
            a is JsonObject && b is JsonObject -> {
                assertEquals("keys at $path", a.keys, b.keys)
                for (k in a.keys) same(a.getValue(k), b.getValue(k), "$path.$k")
            }
            a is JsonArray && b is JsonArray -> {
                assertEquals("size at $path", a.size, b.size)
                a.indices.forEach { same(a[it], b[it], "$path[$it]") }
            }
            a.num() != null && b.num() != null -> assertEquals(path, a.num() ?: 0.0, b.num() ?: 0.0, 1e-9)
            else -> assertEquals(path, a, b)
        }
    }

    private fun <T : Any> encoded(c: Coll<T>): JsonArray = JsonArray(c.get(data).map { RecordJson.encode(c.serializer, it) })

    @Test fun seedIsTheSameHousehold() {
        val seed = web.getValue("seed").jsonObject
        for (c in Collections.all) {
            val expected = seed[c.key] ?: error("web seed has no ${c.key}")
            same(expected, encoded(c), c.key)
        }
    }

    @Test fun homeCardsInTheWebOrder() {
        val expected = web.arr("cards").map { it.jsonPrimitive.content }
        assertEquals(expected, Attention.build(data, today, "all").map { it.key })
    }

    @Test fun spendingOverview() {
        val o = web.getValue("overview").jsonObject
        val approved = Spending.counted(data.expenses)
        val month = Spending.inMonth(approved, "2026-11")
        assertEquals(o.getValue("spent").num() ?: 0.0, Spending.total(month), 1e-9)
        assertEquals(o.getValue("lastSpent").num() ?: 0.0, Spending.total(Spending.inMonth(approved, "2026-10")), 1e-9)
        fun slices(k: String, actual: List<Spending.Slice>) {
            val exp = o.arr(k).map { it.jsonObject }
            assertEquals(k, exp.map { it.str("key") }, actual.map { it.key })
            assertEquals(k, exp.map { it.getValue("amount").num() }, actual.map { it.amount })
            assertEquals(k, exp.map { it.getValue("count").jsonPrimitive.int }, actual.map { it.count })
        }
        slices("byCategory", Spending.groupBy(month) { it.categoryId })
        slices("byStore", Spending.groupBy(month.filter { it.storeId != null }) { it.storeId })
        slices("byPerson", Spending.groupBy(month) { it.paidByName })
        slices("byProperty", Spending.groupBy(month) { it.propertyId })
        assertEquals(
            o.arr("monthly6").map { it.jsonObject.str("month") to it.jsonObject.getValue("amount").num() },
            Spending.monthlyTotals(approved, "2026-11", 6).map { it.month to it.amount },
        )
        val budgets = Spending.budgetStatus(data.budgets, data.expenses, "2026-11")
        o.arr("budgets").map { it.jsonObject }.forEachIndexed { i, b ->
            assertEquals(b.str("id"), budgets[i].budget.id)
            assertEquals(b.getValue("spent").num() ?: 0.0, budgets[i].spent, 1e-9)
            assertEquals(b.getValue("fraction").num() ?: 0.0, budgets[i].fraction, 1e-9)
            assertEquals(b.str("level"), budgets[i].level.name)
        }
        assertEquals(o.arr("unpaidStatements").map { it.jsonPrimitive.content }, Spending.unpaidStatements(data.billStatements).map { it.id })
    }

    @Test fun billsSubscriptionsCashAndDuplicates() {
        for (b in web.arr("bills").map { it.jsonObject }) {
            val history = Spending.statementsFor(data.billStatements, b.str("id"))
            assertEquals(b.arr("statements").map { it.jsonPrimitive.content }, history.map { it.id })
            assertEquals(b.arr("unusual").map { it.jsonPrimitive.content }, history.filter { Spending.isUnusual(it, history) }.map { it.id })
        }
        for (s in web.arr("subscriptions").map { it.jsonObject }) {
            val sub = data.subscriptions.first { it.id == s.str("id") }
            assertEquals(s.str("nextRenewal"), Spending.nextRenewal(sub))
            assertEquals(s.getValue("monthlyCost").num() ?: 0.0, Spending.monthlyCost(sub), 1e-9)
        }
        val sub = data.subscriptions.first()
        assertEquals(web.str("yearlyLeap"), Spending.nextRenewal(sub.copy(cycle = app.homemanager.data.model.SubscriptionCycle.yearly, nextRenewal = "2028-02-29")))
        assertEquals(web.str("monthlyEnd"), Spending.nextRenewal(sub.copy(cycle = app.homemanager.data.model.SubscriptionCycle.monthly, nextRenewal = "2026-01-31")))
        for (c in web.arr("cash").map { it.jsonObject }) {
            assertEquals(c.getValue("balance").num() ?: 0.0, Spending.cashBalance(data.cash, c.str("staffId")), 1e-9)
        }
        val first = data.expenses.first()
        val d = web.getValue("duplicate").jsonObject
        assertEquals(d.getValue("sameStore").strOrNull(), Spending.findDuplicate(data.expenses, Spending.Draft(date = first.date, amount = first.amount, storeId = first.storeId))?.id)
        assertEquals(d.getValue("otherDay").strOrNull(), Spending.findDuplicate(data.expenses, Spending.Draft(date = "2020-01-01", amount = first.amount, storeId = first.storeId))?.id)
    }

    @Test fun csvExport() {
        val names = mapOf("prop-home" to "Home", "prop-farm" to "Farm")
        val csv = Spending.expensesCSV(data.stores, Spending.inMonth(data.expenses, "2026-11"), { names[it] ?: "—" }, { id -> data.categories.firstOrNull { it.id == id }?.name ?: "—" })
        assertEquals(web.str("csv"), csv)
        val e = Expense(id = "x", date = "2026-11-10", amount = 10.125, vat = 1.005, categoryId = "cat-groceries", propertyId = "p", paidByName = "You", note = "Milk, eggs \"fresh\"", method = app.homemanager.data.model.ExpenseMethod.mada)
        assertEquals(web.str("csvQuoted"), Spending.expensesCSV(emptyList(), listOf(e), { "Home" }, { "Groceries" }))
    }

    @Test fun assetsAndJobs() {
        for (a in web.arr("assets").map { it.jsonObject }) {
            val asset = data.assets.first { it.id == a.str("id") }
            val cost = data.assetCosts.firstOrNull { it.assetId == asset.id }
            assertEquals(asset.id, a.getValue("value").num(), AssetMath.estimatedValue(asset, cost, today))
            assertEquals(asset.id, a.getValue("tco").num(), AssetMath.totalCostOfOwnership(asset, cost, data.expenses, data.jobs, data.jobLogs))
            assertEquals(asset.id, a.getValue("oilDue").strOrNull(), AssetMath.oilChangeDue(asset))
            assertEquals(asset.id, a.getValue("latestKm").num(), AssetMath.latestKm(asset))
            assertEquals(
                asset.id,
                a.arr("dates").map { it.jsonObject.let { d -> Triple(d.str("kind"), d.str("date"), d.getValue("days").jsonPrimitive.int) } },
                AssetMath.assetDates(asset, today).map { Triple(it.kind.name, it.date, it.days) },
            )
        }
        for (j in web.arr("jobs").map { it.jsonObject }) {
            val job = data.jobs.first { it.id == j.str("id") }
            assertEquals(j.str("level"), AssetMath.jobLevel(job, today).name)
            assertEquals(j.getValue("nextDueAfter").strOrNull(), AssetMath.nextDueAfter(job, today))
            assertEquals(j.getValue("nextDueAfterMonthEnd").strOrNull(), AssetMath.nextDueAfter(job, "2026-08-31"))
        }
    }

    @Test fun leaveTasksAndClearance() {
        val l = web.getValue("leave").jsonObject
        assertEquals(
            l.arr("overlaps").map { it.jsonObject.let { o -> listOf(o.str("a"), o.str("b"), o.str("start"), o.str("end")) } },
            StaffExtras.leaveOverlaps(data.leaves, today).map { listOf(it.a.id, it.b.id, it.start, it.end) },
        )
        for ((key, year) in listOf("taken2026" to 2026, "taken2027" to 2027)) {
            for (t in l.arr(key).map { it.jsonObject }) {
                val actual = StaffExtras.daysTakenInYear(data.leaves, t.str("staffId"), year)
                for ((type, days) in actual) assertEquals("$key ${t.str("staffId")} $type", t.getValue(type.name).jsonPrimitive.int, days)
            }
        }
        for (o in l.arr("onLeave").map { it.jsonObject }) {
            assertEquals(o.arr("staff").map { it.jsonPrimitive.content }, data.staff.filter { StaffExtras.onLeave(data.leaves, it.id, o.str("date")) != null }.map { it.id })
        }
        for (t in web.arr("tasks").map { it.jsonObject }) {
            assertEquals(t.str("date"), t.arr("ids").map { it.jsonPrimitive.content }, StaffExtras.tasksForDay(data.tasks, t.str("date")).map { it.id })
        }
        for (c in web.arr("clearance").map { it.jsonObject }) {
            val staff = data.staff.first { it.id == c.str("staffId") }
            val lines = StaffExtras.defaultClearanceLines(staff, data.staffData, today) { "x" }
            assertEquals(
                c.arr("lines").map { it.jsonObject.let { x -> listOf(x.str("labelEn"), x.str("labelAr"), x.getValue("amount").num(), x.str("kind")) } },
                lines.map { listOf(it.labelEn, it.labelAr, it.amount, it.kind.name) },
            )
            assertEquals(c.getValue("total").num() ?: 0.0, StaffExtras.clearanceTotal(lines), 1e-9)
            assertEquals(c.getValue("dailyRate").num() ?: 0.0, StaffExtras.dailyRate(staff, today), 1e-9)
        }
    }

    /** "Salary paid up to" (Staff.paidThrough) and one unpaid entry per person, against the web's payroll.ts. */
    @Test fun paidThroughMatchesTheWeb() {
        val p = web.getValue("paidThrough").jsonObject
        val paidThroughOf = p.getValue("paidThroughOf").jsonObject.mapValues { it.value.jsonPrimitive.content }
        val base = Seed.build(LocalDate.parse(today), Instant.parse(web.str("now")))
        val data = base.copy(
            staff = base.staff.map { s -> paidThroughOf[s.id]?.let { s.copy(paidThrough = it) } ?: s },
            payments = base.payments.filter { it.month < "2026-09" },
        )
        val alerts = Payroll.buildAlerts(data.staffData, today).filterIsInstance<Alert.Salary>()
        assertEquals(
            p.arr("alerts").map { it.jsonObject.let { a -> Triple(a.str("staffId"), a.str("month"), a.getValue("amount").num()) } },
            alerts.map { Triple(it.staffId, it.month, it.amount) },
        )
        fun groups(list: List<Payroll.SalaryGroup>) = list.map { Triple(it.staffId, it.months, it.amount) }
        fun webGroups(k: String) = p.arr(k).map { g ->
            g.jsonObject.let { Triple(it.str("staffId"), it.arr("months").map { m -> m.jsonPrimitive.content }, it.getValue("amount").num()) }
        }
        assertEquals(webGroups("groups"), groups(Payroll.groupSalaryAlerts(Payroll.buildAlerts(data.staffData, today))))
        assertEquals(webGroups("seedGroups"), groups(Payroll.groupSalaryAlerts(Payroll.buildAlerts(base.staffData, today))))
        for (m in p.arr("months").map { it.jsonObject }) {
            val s = data.staff.first { it.id == m.str("staffId") }
            val month = m.str("month")
            assertEquals("${s.id} $month", m.getValue("paid").jsonPrimitive.boolean, Payroll.isMonthPaid(s, data.payments, month))
            assertEquals("${s.id} $month", m.getValue("before").jsonPrimitive.boolean, Payroll.paidBeforeApp(s, month))
        }
        for (c in p.arr("clearance").map { it.jsonObject }) {
            val s = data.staff.first { it.id == c.str("staffId") }
            val lines = StaffExtras.defaultClearanceLines(s, data.staffData, today) { "x" }
            assertEquals(
                c.arr("lines").map { it.jsonObject.let { x -> listOf(x.str("labelEn"), x.str("labelAr"), x.getValue("amount").num(), x.str("kind")) } },
                lines.map { listOf(it.labelEn, it.labelAr, it.amount, it.kind.name) },
            )
            assertEquals(c.getValue("total").num() ?: 0.0, StaffExtras.clearanceTotal(lines), 1e-9)
        }
    }

    @Test fun zatcaQr() {
        val z = web.getValue("zatca").jsonObject
        val sample = ReceiptQR("Panda Retail Co.", "300000000000003", "2026-11-29T10:15:00Z", 128.75, 16.79)
        val arabic = ReceiptQR("بنده للتجزئة", "300000000000003", "2026-11-28T18:42:10Z", 115.0, 15.0)
        assertEquals(z.str("sample"), Zatca.encode(sample))
        assertEquals(z.str("arabic"), Zatca.encode(arabic))
        assertEquals(z.str("emoji"), Zatca.encode(sample.copy(seller = "Café 🍕 ☕")))
        assertEquals(arabic, Zatca.decode(z.str("arabic")))
        assertEquals("2026-11-28", Zatca.qrDate(arabic))
        assertEquals(sample.copy(seller = "Café 🍕 ☕"), Zatca.decode(z.str("emoji")))
        for (s in listOf("hello world", "https://example.com", "", "AQ==")) assertNull(s, Zatca.decode(s))
        assertEquals(z.arr("bytes").map { it.jsonPrimitive.int }, Zatca.base64ToBytes("AQVQYW5kYQ==")?.map { it.toInt() and 0xff })
    }

    @Test fun nameMatching() {
        val m = web.getValue("match").jsonObject
        val samples = listOf("أحمد", "إبراهيم", "مَدْرَسَة", "Hello, World!", "  Dish   Soap  ", "مستشفى")
        assertEquals(m.arr("normalize").map { it.jsonPrimitive.content }, samples.map(NameMatch::normalize))
        val pairs = listOf("Dish Soap" to "dish soap", "tomatos" to "Tomatoes", "abc" to "", "kitten" to "sitting")
        assertEquals(m.arr("similarity").map { it.num() }, pairs.map { NameMatch.similarity(it.first, it.second) })
        assertEquals(m.getValue("levenshtein").jsonPrimitive.int, NameMatch.levenshtein("kitten", "sitting"))
        val items = listOf("Tomatoes", "Panda", "Dish soap", "طماطم", "Tamimi Markets", "Fresh milk", "AC filter 20×25")
        val typed = listOf("tomatos", "Panda supermarket", "طماطيم", "Batteries", "dish  SOAP!", "tamimi", "milk", "fresh mlk", "ac filter", "أحمد", "Pandaa", "super panda")
        m.arr("best").forEachIndexed { i, e ->
            val r = NameMatch.bestMatch(typed[i], items, { listOf(it) })
            if (e is JsonNull) {
                assertNull(typed[i], r)
            } else {
                assertEquals(typed[i], e.jsonObject.str("item"), r?.item)
                assertEquals(typed[i], e.jsonObject.getValue("score").num() ?: 0.0, r?.score ?: -1.0, 1e-12)
            }
        }
        assertEquals(m.arr("best85").map { it.strOrNull() }, typed.map { NameMatch.bestMatch(it, items, { x -> listOf(x) }, 0.85)?.item })
    }

    @Test fun nationalitiesMatchTheWeb() {
        val list = web.arr("nationalities")
        assertEquals(true, list.size > 100)
        for (e in list) {
            val o = e.jsonObject
            val v = o.str("value")
            assertEquals("en adjective of '$v'", o.str("adjectiveEn"), Nationalities.adjective(v, arabic = false))
            assertEquals("ar adjective of '$v'", o.str("adjectiveAr"), Nationalities.adjective(v, arabic = true))
            assertEquals("en label of '$v'", o.str("labelEn"), Nationalities.label(v, arabic = false))
            assertEquals("ar label of '$v'", o.str("labelAr"), Nationalities.label(v, arabic = true))
        }
    }

    /** The cases in the web's src/lib/__tests__/features.test.ts ("nationalities"). */
    @Test fun nationalitiesLikeTheWebTests() {
        assertEquals("Filipino", Nationalities.adjective("Philippines", arabic = false))
        assertEquals("الفلبينية", Nationalities.adjective("Philippines", arabic = true))
        assertEquals("الفلبينية", Nationalities.adjective(" filipina ", arabic = true))
        assertEquals("Filipino", Nationalities.adjective("فلبينية", arabic = false))
        assertEquals("Indonesian", Nationalities.adjective("اندونيسيا", arabic = false))
        assertEquals("سريلانكا", Nationalities.label("Sri Lankan", arabic = true))
        assertEquals("India", Nationalities.label("الهند", arabic = false))
        assertEquals("Atlantis", Nationalities.adjective("Atlantis", arabic = true))
        assertEquals("", Nationalities.label("", arabic = true))
    }

    @Test fun qrStickerMatrixIsSquare() {
        val m = QrCodes.matrix("homemanager://assets/as-car1")
        assertEquals(m.size, m.first().size)
        assertEquals(true, QrCodes.svg("homemanager://assets/as-car1").startsWith("<svg"))
        assertEquals(null, web["unused"]?.jsonPrimitive?.booleanOrNull)
    }
}
