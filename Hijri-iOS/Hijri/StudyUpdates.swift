import Foundation
import SwiftUI
import UserNotifications
import CryptoKit

private struct EducationAuthority: Identifiable {
    let id: String
    let arabic: String
    let english: String

    var label: String { tr(arabic, english) }
    var url: URL { URL(string: "https://sites.moe.gov.sa/\(id)/")! }

    static let all: [Self] = [
        .init(id: "north", arabic: "الحدود الشمالية", english: "Northern Borders"),
        .init(id: "jouf", arabic: "الجوف", english: "Al Jouf"),
        .init(id: "tabuk", arabic: "تبوك", english: "Tabuk"),
        .init(id: "hail", arabic: "حائل", english: "Hail"),
        .init(id: "sharqia", arabic: "المنطقة الشرقية", english: "Eastern Region"),
        .init(id: "ahsaa", arabic: "الأحساء", english: "Al Ahsa"),
        .init(id: "riyadh", arabic: "الرياض", english: "Riyadh"),
        .init(id: "qassim", arabic: "القصيم", english: "Qassim"),
        .init(id: "madinah", arabic: "المدينة المنورة", english: "Madinah"),
        .init(id: "makkah", arabic: "مكة المكرمة", english: "Makkah"),
        .init(id: "taif", arabic: "الطائف", english: "Taif"),
        .init(id: "jeddah", arabic: "جدة", english: "Jeddah"),
        .init(id: "baha", arabic: "الباحة", english: "Al Baha"),
        .init(id: "aseer", arabic: "عسير", english: "Aseer"),
        .init(id: "najran", arabic: "نجران", english: "Najran"),
        .init(id: "jazan", arabic: "جازان", english: "Jazan")
    ]
}

private struct StudyNotice: Identifiable {
    let title: String
    let published: Date
    let days: [Date]
    let source: URL
    var id: String {
        let identity = "\(published.timeIntervalSince1970):\(title)"
        return SHA256.hash(data: Data(identity.utf8)).map { String(format: "%02x", $0) }.joined()
    }
}

private enum StudyReadError: Error {
    case unsupportedResponse
}

private enum EducationSite {
    static var calendar: Calendar { SaudiCalendar.calendar }

    static let spa = URL(string: "https://www.spa.gov.sa/ar")!

    static func load(_ authority: EducationAuthority, table: UmmAlQura) async throws -> [StudyNotice] {
        async let authorityResult = regionalNotices(authority, table: table)
        async let spaResult = agencyNotices(authority, table: table)
        let results = await [authorityResult, spaResult]
        let successful = results.compactMap { try? $0.get() }
        guard !successful.isEmpty else { throw StudyReadError.unsupportedResponse }
        var seen = Set<String>()
        return successful.flatMap { $0 }.sorted { $0.published > $1.published }
            .filter { seen.insert(normalized($0.title) + $0.days.description).inserted }
    }

    private static func regionalNotices(_ authority: EducationAuthority, table: UmmAlQura) async -> Result<[StudyNotice], Error> {
        do {
            let page = try await fetch(authority.url) { url in
                url.host == "sites.moe.gov.sa" && url.path.split(separator: "/").first == authority.id[...]
            }
            return .success(try parse(page, authority: authority, table: table, now: Date()))
        } catch { return .failure(error) }
    }

    private static func agencyNotices(_ authority: EducationAuthority, table: UmmAlQura) async -> Result<[StudyNotice], Error> {
        do {
            let page = try await fetch(spa) { url in
                ["www.spa.gov.sa", "spa.gov.sa"].contains(url.host ?? "") &&
                    url.path.split(separator: "/").first == "ar"
            }
            let props = try nextPage(page)
            let news = props["mainNews"] as? [[String: Any]]
            let details = props["newsDetails"] as? [String: Any]
            guard news != nil || details != nil else { throw StudyReadError.unsupportedResponse }
            let records = (details.map { [$0] } ?? []) + Array((news ?? []).prefix(100))
            let now = Date()
            let today = calendar.startOfDay(for: now)
            guard let lastDay = calendar.date(byAdding: .day, value: 7, to: today) else {
                throw StudyReadError.unsupportedResponse
            }
            let region = normalized(authority.arabic).trimmingCharacters(in: .whitespaces)
            let escapedRegion = NSRegularExpression.escapedPattern(for: region)
            let scope = "(?:تعليم|التعليم|مدارس|مدارس تعليم)(?: بمنطقه| بمحافظه| منطقه| محافظه)? " + escapedRegion + " "
            let localDecision = "(?:الدراسه|الحضور|التعليم الحضوري)(?: [\\p{L}0-9]+){0,8} (?:في|بمنطقه|بمحافظه) " + escapedRegion + " "
            return .success(records.compactMap { record in
                guard record["locale"] as? String == "ar",
                      let uuid = nonEmpty(record["uuid"]),
                      uuid.range(of: #"^N[0-9]{1,15}$"#, options: .regularExpression) != nil,
                      let title = nonEmpty(record["title"]),
                      let rawTimestamp = (record["published_at"] as? NSNumber)?.doubleValue ??
                        nonEmpty(record["published_at"]).flatMap(Double.init),
                      (1...7_258_118_400).contains(rawTimestamp),
                      let source = URL(string: spa.absoluteString + "/" + uuid) else { return nil }
                let published = Date(timeIntervalSince1970: rawTimestamp)
                let headline = plain(title)
                let body = plain(nonEmpty(record["content"]) ?? "")
                guard (-300...1_209_600).contains(now.timeIntervalSince(published)),
                      !deniesDecision(headline + " " + body) else { return nil }

                let clauses = [headline] + body.components(separatedBy: CharacterSet(charactersIn: ".!؟؛\n"))
                let scoped = clauses.filter { clause in
                    guard isDecision(clause) else { return false }
                    let text = normalized(clause)
                    let context = text.components(separatedBy: " بسبب ").first ?? text
                    return context.range(of: scope, options: .regularExpression) != nil ||
                        context.range(of: localDecision, options: .regularExpression) != nil ||
                        context.contains(" جميع مدارس المملكه ")
                }
                guard !scoped.isEmpty,
                      !(headline + " " + body).contains("باستثناء") else { return nil }
                let headlineDates = days(in: headline, published: published, table: table)
                let dates = headlineDates.isEmpty ? days(in: scoped.joined(separator: " "), published: published, table: table) : headlineDates
                guard dates.contains(where: { today <= $0 && $0 <= lastDay }) else { return nil }
                return StudyNotice(title: headline, published: published, days: dates, source: source)
            })
        } catch { return .failure(error) }
    }

    private static func fetch(_ url: URL, validate: (URL) -> Bool) async throws -> String {
        let request = URLRequest(url: url, timeoutInterval: 12)
        let (bytes, response) = try await URLSession.shared.bytes(for: request)
        guard let http = response as? HTTPURLResponse, http.statusCode == 200,
              let finalURL = http.url, finalURL.scheme == "https", validate(finalURL) else {
            throw StudyReadError.unsupportedResponse
        }
        var payload = Data()
        for try await byte in bytes {
            guard payload.count < 2_000_000 else { throw StudyReadError.unsupportedResponse }
            payload.append(byte)
        }
        return String(decoding: payload, as: UTF8.self)
    }

    private static func nextPage(_ html: String) throws -> [String: Any] {
        let script = try NSRegularExpression(pattern: #"<script\b[^>]*\bid\s*=\s*["']__NEXT_DATA__["'][^>]*>(.*?)</script\s*>"#,
                                             options: [.caseInsensitive, .dotMatchesLineSeparators])
        guard let match = script.firstMatch(in: html, range: NSRange(html.startIndex..., in: html)),
              let range = Range(match.range(at: 1), in: html),
              let payload = try JSONSerialization.jsonObject(with: Data(html[range].utf8)) as? [String: Any],
              let props = payload["props"] as? [String: Any],
              let page = props["pageProps"] as? [String: Any] else {
            throw StudyReadError.unsupportedResponse
        }
        return page
    }

    private static func parse(_ html: String, authority: EducationAuthority, table: UmmAlQura, now: Date) throws -> [StudyNotice] {
        let page = try nextPage(html)
        guard let context = page["contextUrl"] as? String,
              context.trimmingCharacters(in: CharacterSet(charactersIn: "/")).lowercased() == authority.id else {
            throw StudyReadError.unsupportedResponse
        }
        let news = page["newsList"] as? [[String: Any]]
        let announcements = page["announcementsList"] as? [[String: Any]]
        guard news != nil || announcements != nil,
              let lastDay = calendar.date(byAdding: .day, value: 7, to: calendar.startOfDay(for: now)) else {
            throw StudyReadError.unsupportedResponse
        }
        let today = calendar.startOfDay(for: now)
        var seen = Set<String>()
        let records = Array((news ?? []).prefix(100)) + Array((announcements ?? []).prefix(100))
        return records.compactMap { record in
            let title = plain(nonEmpty(record["pageTitle"]) ?? nonEmpty(record["Title"]) ?? "")
            let description = plain(nonEmpty(record["pageDescription"]) ?? "")
            guard isDecision(title), !deniesDecision(description),
                  let published = publication(nonEmpty(record["ArticleStartDate"]) ?? nonEmpty(record["Created"]) ?? ""),
                  (-300...1_209_600).contains(now.timeIntervalSince(published)) else { return nil }
            let headlineDays = days(in: title, published: published, table: table)
            let dates = headlineDays.isEmpty ? days(in: title + " " + description, published: published, table: table) : headlineDays
            guard dates.contains(where: { today <= $0 && $0 <= lastDay }) else { return nil }
            let notice = StudyNotice(title: title, published: published, days: dates, source: authority.url)
            return seen.insert(notice.id).inserted ? notice : nil
        }.sorted { $0.published > $1.published }
    }

    private static func nonEmpty(_ value: Any?) -> String? {
        guard let value = value as? String else { return nil }
        let clean = value.trimmingCharacters(in: .whitespacesAndNewlines)
        return clean.isEmpty || clean == "null" ? nil : clean
    }

    private static func plain(_ text: String) -> String {
        let clean = text.replacingOccurrences(of: "<[^>]*>", with: " ", options: .regularExpression)
            .replacingOccurrences(of: "&nbsp;", with: " ")
            .replacingOccurrences(of: "&amp;", with: "&")
            .trimmingCharacters(in: .whitespacesAndNewlines)
        return String(clean.prefix(2_000))
    }

    private static func normalized(_ text: String) -> String {
        let letters = text.replacingOccurrences(of: "[\\p{M}ـ]", with: "", options: .regularExpression)
        let translated = letters
            .replacingOccurrences(of: "[أإآٱ]", with: "ا", options: .regularExpression)
            .replacingOccurrences(of: "ة", with: "ه")
            .replacingOccurrences(of: "[ىئ]", with: "ي", options: .regularExpression)
        return " " + translated.replacingOccurrences(of: "[^\\p{L}\\p{N}]+", with: " ", options: .regularExpression) + " "
    }

    private static func deniesDecision(_ text: String) -> Bool {
        let value = normalized(text)
        return ["شائعه", "حقيقه", "نفي", "ينفي", "تنفي", "عدم تعليق", "لا تعليق", "لم يصدر",
                "لم يتقرر", "لن تعلق", "لم تعلق", "لن يتم", "لم يتم", "لا يوجد", "لا صحه",
                "الغاء تعليق", "عدم تحويل", "لا تحويل", "لن تكون", "لن تتحول", "لم تقرر"]
            .contains { value.contains(" \($0) ") || value.contains(" و\($0) ") }
    }

    private static func isDecision(_ title: String) -> Bool {
        guard !deniesDecision(title) else { return false }
        let value = normalized(title)
        guard !["هل", "دليل", "اليه", "ضوابط", "احتمال", "في حال", "في حاله", "يتوقع", "توقعات",
                "متوقع", "يطالب", "مقترح", "مطالبه"].contains(where: { value.contains(" \($0) ") }) else { return false }
        if ["تعليق الدراسه", "تعليق الحضور", "تعليق التعليم الحضوري", "استيناف الدراسه الحضوريه",
            "عوده الدراسه الحضوريه", "استيناف التعليم الحضوري", "انتظام الدراسه الحضوريه"]
            .contains(where: { value.contains($0) }) { return true }
        return (value.contains("عن بعد") || value.contains("عبر منصه مدرستي")) &&
            ["تحويل", "تقرر", "تكون", "اعتماد", "استمرار", "تستمر", "تواصل"].contains { value.contains(" \($0) ") }
    }

    private static func publication(_ text: String) -> Date? {
        let iso = ISO8601DateFormatter()
        iso.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        if let date = iso.date(from: text) { return date }
        iso.formatOptions = [.withInternetDateTime]
        if let date = iso.date(from: text) { return date }
        let formatter = DateFormatter()
        formatter.calendar = calendar
        formatter.timeZone = calendar.timeZone
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM-dd"
        return formatter.date(from: text)
    }

    private static func days(in text: String, published: Date, table: UmmAlQura) -> [Date] {
        let start = calendar.startOfDay(for: published)
        let week = (0...7).compactMap { calendar.date(byAdding: .day, value: $0, to: start) }
        guard week.count == 8 else { return [] }
        let digits = String(text.map { character in
            guard let number = character.wholeNumberValue, let ascii = String(number).first, number <= 9 else { return character }
            return ascii
        })
        guard let matcher = try? NSRegularExpression(pattern: #"(?<![0-9])([0-9]{1,4})[/-]([0-9]{1,2})[/-]([0-9]{1,4})(?![0-9])"#) else { return [] }
        var explicit = Set<Date>()
        for match in matcher.matches(in: digits, range: NSRange(digits.startIndex..., in: digits)) {
            let fields = (1...3).compactMap { Range(match.range(at: $0), in: digits).flatMap { Int(digits[$0]) } }
            guard fields.count == 3 else { return [] }
            let year = fields[0] >= 1000 ? fields[0] : fields[2]
            let day = fields[0] >= 1000 ? fields[2] : fields[0]
            let month = fields[1]
            guard let matchDay = week.first(where: { date in
                if (1300...1600).contains(year) {
                    guard let value = table.convert(date, in: calendar.timeZone) else { return false }
                    return value.year == year && value.month == month && value.day == day
                }
                let value = calendar.dateComponents([.year, .month, .day], from: date)
                return value.year == year && value.month == month && value.day == day
            }) else { return [] }
            explicit.insert(matchDay)
        }
        var timing = normalized(text).replacingOccurrences(of: "عن بعد", with: " ")
        var relative = Set<Date>()
        if timing.range(of: #" بعد غدا?(?= )"#, options: .regularExpression) != nil {
            relative.insert(week[2])
            timing = timing.replacingOccurrences(of: #" بعد غدا?(?= )"#, with: " ", options: .regularExpression)
        }
        if timing.range(of: #" غدا?(?= )"#, options: .regularExpression) != nil { relative.insert(week[1]) }
        if timing.contains(" اليوم ") { relative.insert(week[0]) }
        if !explicit.isEmpty, !relative.isEmpty, explicit != relative { return [] }
        let weekdays = ["الاحد", "الاثنين", "الثلاثاء", "الاربعاء", "الخميس", "الجمعه", "السبت"]
        let value = normalized(text)
        let named = Set(weekdays.enumerated().compactMap { index, name in
            value.contains(" \(name) ") || value.contains(" و\(name) ") ? index + 1 : nil
        })
        var result = explicit.isEmpty ? relative : explicit
        if result.isEmpty {
            let upcoming = value.contains(" القادم ") || value.contains(" المقبل ")
            for day in named {
                let dates = upcoming ? Array(week.dropFirst()) : week
                if let date = dates.first(where: { calendar.component(.weekday, from: $0) == day }) {
                    result.insert(date)
                }
            }
        }
        if !named.isEmpty && Set(result.map { calendar.component(.weekday, from: $0) }) != named { return [] }
        return result.sorted()
    }
}

@MainActor
enum StudyNotifications {
    private static let key = "hijri.studyDelivered"

    static func refreshInBackground(table: UmmAlQura) async {
        let defaults = UserDefaults.standard
        guard defaults.bool(forKey: "hijri.studyAlerts"),
              let authority = EducationAuthority.all.first(where: {
                  $0.id == defaults.string(forKey: "hijri.studyAuthority")
              }),
              let notices = try? await EducationSite.load(authority, table: table) else { return }
        await deliver(notices, authority: authority)
    }

    fileprivate static func deliver(_ notices: [StudyNotice], authority: EducationAuthority) async {
        let center = UNUserNotificationCenter.current()
        let settings = await center.notificationSettings()
        guard settings.authorizationStatus == .authorized || settings.authorizationStatus == .provisional else { return }
        let defaults = UserDefaults.standard
        var delivered = defaults.stringArray(forKey: key) ?? []
        for notice in notices.prefix(5) {
            guard !Task.isCancelled,
                  defaults.bool(forKey: "hijri.studyAlerts"),
                  defaults.string(forKey: "hijri.studyAuthority") == authority.id else { return }
            let id = "study.\(authority.id).\(notice.id)"
            guard !delivered.contains(id) else { continue }
            let content = UNMutableNotificationContent()
            content.title = tr("إعلان دراسي", "School announcement") + " · " + authority.label
            content.body = notice.title
            content.sound = .default
            content.userInfo = ["page": "calendar"]
            do {
                try await center.add(UNNotificationRequest(identifier: id, content: content,
                                                           trigger: UNTimeIntervalNotificationTrigger(timeInterval: 1, repeats: false)))
                guard !Task.isCancelled,
                      defaults.bool(forKey: "hijri.studyAlerts"),
                      defaults.string(forKey: "hijri.studyAuthority") == authority.id else {
                    center.removePendingNotificationRequests(withIdentifiers: [id])
                    return
                }
                delivered.append(id)
                defaults.set(Array(delivered.suffix(240)), forKey: key)
            } catch {
                continue
            }
        }
    }
}

struct StudyUpdatesCard: View {
    let table: UmmAlQura
    @AppStorage("hijri.studyAuthority") private var authorityID = ""
    @AppStorage("hijri.studyAlerts") private var alerts = false
    @State private var notices: [StudyNotice] = []
    @State private var failed = false
    @State private var loading = false
    @State private var refreshID = UUID()

    var body: some View {
        DesignCard {
            VStack(alignment: .leading, spacing: 8) {
                Text(tr("إعلانات الدراسة", "School announcements")).font(.headline)
                Picker(tr("إدارة التعليم", "Education authority"), selection: $authorityID) {
                    Text(tr("اختر الإدارة", "Choose authority")).tag("")
                    ForEach(EducationAuthority.all) { authority in Text(authority.label).tag(authority.id) }
                }
                if let authority = EducationAuthority.all.first(where: { $0.id == authorityID }) {
                    HStack {
                        Link(tr("المصدر الرسمي", "Official source"), destination: authority.url)
                        Spacer()
                        Button(tr("تحديث", "Refresh")) { refreshID = UUID() }
                    }
                    Toggle(tr("إشعارات إعلانات الدراسة", "School announcement notifications"), isOn: $alerts)
                    if loading { ProgressView() }
                    if failed {
                        Text(tr("تعذر التحقق من المصادر الرسمية.", "Could not check the official sources.")).font(.caption)
                    } else if !loading && notices.isEmpty {
                        Text(tr("لم يُعثر على إعلانات سارية في المصادر التي أمكن التحقق منها.", "No current notices found in the sources checked.")).font(.caption)
                    }
                    ForEach(notices.prefix(5)) { notice in
                        VStack(alignment: .leading) {
                            Link(notice.title, destination: notice.source)
                            Text(notice.days.map {
                                DateLabels.date($0, hijri: false, table: table, timeZone: EducationSite.calendar.timeZone)
                            }.joined(separator: " · ")).font(.caption)
                        }
                    }
                }
            }
        }
        .onChange(of: alerts) { enabled in
            guard enabled else { return }
            Task {
                let granted = (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])) ?? false
                guard alerts else { return }
                if !granted { alerts = false }
                refreshID = UUID()
            }
        }
        .task(id: authorityID + refreshID.uuidString) {
            notices = []
            failed = false
            loading = false
            guard let authority = EducationAuthority.all.first(where: { $0.id == authorityID }) else { return }
            loading = true
            do {
                let items = try await EducationSite.load(authority, table: table)
                guard !Task.isCancelled else { return }
                notices = items
                if alerts { await StudyNotifications.deliver(items, authority: authority) }
            } catch {
                guard !Task.isCancelled else { return }
                failed = true
            }
            loading = false
        }
    }
}
