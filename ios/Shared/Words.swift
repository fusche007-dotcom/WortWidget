import Foundation
import SwiftUI

/// Одна словарная статья. `id` — номер строки в words.tsv (тот же файл, что и в Android-версии).
struct Word: Identifiable, Hashable {
    let id: Int
    let level: String
    let word: String
    let article: String
    let plural: String
    let translation: String
    let exampleDe: String
    let exampleRu: String

    var isNoun: Bool { !article.isEmpty }
    var fullWord: String { isNoun ? "\(article) \(word)" : word }
    var pluralText: String { plural.isEmpty ? "" : "die \(plural)" }

    /// Первое значение перевода: "сообщение; новость" -> "сообщение".
    var shortTranslation: String {
        let first = translation.split(whereSeparator: { $0 == ";" || $0 == "," }).first
        return first.map { String($0).trimmingCharacters(in: .whitespaces) } ?? translation
    }

    var genderName: String {
        switch article {
        case "der": return "мужской род"
        case "die": return "женский род"
        case "das": return "средний род"
        default: return "слово"
        }
    }

    var articleColor: Color { Word.color(for: article) }

    static func color(for article: String) -> Color {
        switch article {
        case "der": return Color(red: 0.18, green: 0.50, blue: 0.93)
        case "die": return Color(red: 0.90, green: 0.28, blue: 0.30)
        case "das": return Color(red: 0.17, green: 0.66, blue: 0.29)
        default: return Color.gray
        }
    }

    static let sample = Word(id: 0, level: "A1", word: "Hund", article: "der", plural: "Hunde",
                             translation: "собака", exampleDe: "Der Hund bellt laut.", exampleRu: "Собака громко лает.")
}

enum WordStore {
    static let levels = ["A1", "A2", "B1", "B2"]
    static let all: [Word] = load()

    private static func load() -> [Word] {
        guard let url = Bundle.main.url(forResource: "words", withExtension: "tsv"),
              let text = try? String(contentsOf: url, encoding: .utf8) else { return [] }
        var list: [Word] = []
        for line in text.components(separatedBy: "\n") {
            if line.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || line.hasPrefix("#") { continue }
            let c = line.components(separatedBy: "\t").map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            if c.count < 7 { continue }
            list.append(Word(id: list.count, level: c[0], word: c[1], article: c[2], plural: c[3],
                             translation: c[4], exampleDe: c[5], exampleRu: c[6]))
        }
        return list
    }
}

/// Слово для виджета: меняется каждые 4 часа; кнопка «Дальше» сдвигает очередь на одно слово.
enum WordPicker {
    static let slot: TimeInterval = 4 * 3600
    static let skipKey = "widgetSkip"

    static func slotIndex(_ date: Date) -> Int {
        let local = date.timeIntervalSince1970 + Double(TimeZone.current.secondsFromGMT(for: date))
        return Int(floor(local / slot))
    }

    static func nextSlotStart(after date: Date) -> Date {
        let offset = Double(TimeZone.current.secondsFromGMT(for: date))
        return Date(timeIntervalSince1970: Double(slotIndex(date) + 1) * slot - offset + 1)
    }

    static func word(at date: Date, skip: Int = UserDefaults.standard.integer(forKey: skipKey)) -> Word {
        let all = WordStore.all
        let n = all.count
        guard n > 0 else { return Word.sample }
        let k = ((slotIndex(date) + skip) % n + n) % n
        let step = gcd(7919, n) == 1 ? 7919 : 1   // перемешивает порядок, проходя каждое слово ровно один раз
        return all[(k * step) % n]
    }

    private static func gcd(_ a: Int, _ b: Int) -> Int { b == 0 ? a : gcd(b, a % b) }
}
