import Testing
@testable import HomeManager

@Suite("Dates (port of src/lib/dates.ts)")
struct DatesTests {
    @Test func addDaysCrossesMonthsAndYears() {
        #expect(Dates.addDays("2026-11-29", 1) == "2026-11-30")
        #expect(Dates.addDays("2026-11-30", 1) == "2026-12-01")
        #expect(Dates.addDays("2026-12-31", 1) == "2027-01-01")
        #expect(Dates.addDays("2027-03-01", -1) == "2027-02-28")
        #expect(Dates.addDays("2028-03-01", -1) == "2028-02-29")
        #expect(Dates.addDays("2026-01-10", 730) == "2028-01-10")
    }

    @Test func daysBetweenIsSigned() {
        #expect(Dates.daysBetween("2026-11-29", "2026-12-20") == 21)
        #expect(Dates.daysBetween("2026-11-29", "2026-11-26") == -3)
        #expect(Dates.daysBetween("2024-01-01", "2025-01-01") == 366)
        #expect(Dates.daysBetween("1999-12-31", "2000-03-01") == 61)
    }

    @Test func dayNumbersRoundTrip() {
        for n in stride(from: -800_000, through: 800_000, by: 997) {
            #expect(Dates.dayNumber(Dates.civil(fromDayNumber: n)) == n)
        }
        #expect(Dates.dayNumber(.init(year: 1970, month: 1, day: 1)) == 0)
        #expect(Dates.format(Dates.civil(fromDayNumber: 20_786)) == "2026-11-29")
    }

    @Test func monthArithmetic() {
        #expect(Dates.addMonths("2026-11", 1) == "2026-12")
        #expect(Dates.addMonths("2026-12", 1) == "2027-01")
        #expect(Dates.addMonths("2026-01", -1) == "2025-12")
        #expect(Dates.addMonths("2026-05", -29) == "2023-12")
        #expect(Dates.monthsBetween("2025-11", "2026-02") == 3)
        #expect(Dates.monthsBetween("2026-02", "2025-11") == -3)
        #expect(Dates.monthRange("2026-11", "2027-02") == ["2026-11", "2026-12", "2027-01", "2027-02"])
        #expect(Dates.monthRange("2027-02", "2026-11").isEmpty)
        #expect(Dates.monthRange("2026-11", "2026-11") == ["2026-11"])
    }

    @Test func lastDayOfMonthHandlesLeapYears() {
        #expect(Dates.lastDayOfMonth("2026-02") == "2026-02-28")
        #expect(Dates.lastDayOfMonth("2028-02") == "2028-02-29")
        #expect(Dates.lastDayOfMonth("2100-02") == "2100-02-28")
        #expect(Dates.lastDayOfMonth("2000-02") == "2000-02-29")
        #expect(Dates.lastDayOfMonth("2026-11") == "2026-11-30")
        #expect(Dates.lastDayOfMonth("2026-12") == "2026-12-31")
    }

    @Test func validation() {
        #expect(Dates.isValidISODate("2026-11-29"))
        #expect(!Dates.isValidISODate("2026-02-30"))
        #expect(!Dates.isValidISODate("2026-13-01"))
        #expect(!Dates.isValidISODate("26-11-29"))
        #expect(!Dates.isValidISODate("٢٠٢٦-١١-٢٩"))
        #expect(!Dates.isValidISODate(nil))
        #expect(Dates.isValidMonthKey("2026-11"))
        #expect(!Dates.isValidMonthKey("2026-00"))
        #expect(!Dates.isValidMonthKey("2026-13"))
        #expect(!Dates.isValidMonthKey("2026-1"))
    }

    @Test func parseNormalisesLikeJavaScriptDate() {
        #expect(Dates.format(Dates.parse("2026-02-30")) == "2026-03-02")
        #expect(Dates.format(Dates.parse("2026-11")) == "2026-11-01")
    }

    @Test func lengthOfServiceCountsCompletedMonths() {
        let a = Dates.lengthOfService(start: "2022-04-10", end: "2026-11-29")
        #expect(a.years == 4 && a.months == 7)
        let b = Dates.lengthOfService(start: "2022-04-30", end: "2026-11-29")
        #expect(b.years == 4 && b.months == 6)
        let c = Dates.lengthOfService(start: "2026-11-01", end: "2026-11-29")
        #expect(c.years == 0 && c.months == 0)
        let d = Dates.lengthOfService(start: "2027-01-01", end: "2026-11-29")
        #expect(d.years == 0 && d.months == 0)
    }

    @Test func addMonthsToDateClampsTheDay() {
        #expect(Dates.addMonths(toDate: "2026-01-31", 1) == "2026-02-28")
        #expect(Dates.addMonths(toDate: "2026-06-15", 6) == "2026-12-15")
        #expect(Dates.addMonths(toDate: "2026-11-30", 3) == "2027-02-28")
    }

    @Test func todayUsesGregorianCalendar() {
        let date = Dates.date(from: "2026-11-29")
        #expect(Dates.toISODate(date) == "2026-11-29")
    }
}
