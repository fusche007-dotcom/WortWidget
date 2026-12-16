import Foundation
import SwiftUI
import AVFoundation

enum QuizMode: String, CaseIterable, Identifiable {
    case deRu = "DE → RU"
    case ruDe = "RU → DE"
    case article = "Артикли"
    var id: String { rawValue }
}

struct Question: Equatable {
    let word: Word
    let options: [String]
    let answer: String
}

/// Прогресс и настройки; всё хранится только на телефоне.
final class AppStore: ObservableObject {
    let words = WordStore.all
    private let d = UserDefaults.standard

    @Published var favorites: Set<Int> { didSet { d.set(Array(favorites), forKey: "favorites") } }
    @Published var learned: Set<Int> { didSet { d.set(Array(learned), forKey: "learned") } }
    @Published var levels: Set<String> { didSet { d.set(Array(levels), forKey: "levels") } }
    @Published var currentId: Int { didSet { d.set(currentId, forKey: "current") } }
    @Published var seen: Int { didSet { d.set(seen, forKey: "seen") } }
    @Published var quizCorrect: Int { didSet { d.set(quizCorrect, forKey: "quizCorrect") } }
    @Published var quizTotal: Int { didSet { d.set(quizTotal, forKey: "quizTotal") } }
    @Published var bestStreak: Int { didSet { d.set(bestStreak, forKey: "bestStreak") } }

    init() {
        favorites = Set(d.array(forKey: "favorites") as? [Int] ?? [])
        learned = Set(d.array(forKey: "learned") as? [Int] ?? [])
        levels = Set(d.stringArray(forKey: "levels") ?? WordStore.levels)
        currentId = d.object(forKey: "current") as? Int ?? -1
        seen = d.integer(forKey: "seen")
        quizCorrect = d.integer(forKey: "quizCorrect")
        quizTotal = d.integer(forKey: "quizTotal")
        bestStreak = d.integer(forKey: "bestStreak")
        if current == nil { next() }
    }

    var current: Word? { words.indices.contains(currentId) ? words[currentId] : nil }

    var pool: [Word] {
        let p = words.filter { levels.contains($0.level) }
        return p.isEmpty ? words : p
    }

    func next() {
        let base = pool
        let fresh = base.filter { !learned.contains($0.id) && $0.id != currentId }
        if let w = (fresh.isEmpty ? base : fresh).randomElement() {
            currentId = w.id
            seen += 1
        }
    }

    func toggleFavorite(_ w: Word) {
        if favorites.contains(w.id) { favorites.remove(w.id) } else { favorites.insert(w.id) }
    }

    func toggleLearned(_ w: Word) {
        if learned.contains(w.id) { learned.remove(w.id) } else { learned.insert(w.id) }
    }

    func toggleLevel(_ level: String) {
        if levels.contains(level) { levels.remove(level) } else { levels.insert(level) }
    }

    func resetProgress() {
        favorites = []
        learned = []
        seen = 0
        quizCorrect = 0
        quizTotal = 0
        bestStreak = 0
    }

    func question(_ mode: QuizMode) -> Question? {
        let p = pool
        switch mode {
        case .article:
            guard let w = p.filter({ $0.isNoun }).randomElement() else { return nil }
            return Question(word: w, options: ["der", "die", "das"], answer: w.article)
        case .deRu, .ruDe:
            guard p.count >= 4, let w = p.randomElement() else { return nil }
            func label(_ x: Word) -> String { mode == .deRu ? x.translation : x.fullWord }
            var wrong: [String] = []
            for x in p.shuffled() where x.id != w.id && x.isNoun == w.isNoun {
                let l = label(x)
                if l != label(w) && !wrong.contains(l) { wrong.append(l) }
                if wrong.count == 3 { break }
            }
            for x in p.shuffled() where wrong.count < 3 && x.id != w.id {
                let l = label(x)
                if l != label(w) && !wrong.contains(l) { wrong.append(l) }
            }
            return Question(word: w, options: (wrong + [label(w)]).shuffled(), answer: label(w))
        }
    }
}

/// Озвучка встроенным голосом iOS.
final class Speaker {
    static let shared = Speaker()
    private let synth = AVSpeechSynthesizer()

    func say(_ text: String) {
        try? AVAudioSession.sharedInstance().setCategory(.playback, mode: .spokenAudio, options: [.duckOthers])
        let u = AVSpeechUtterance(string: text)
        u.voice = AVSpeechSynthesisVoice(language: "de-DE")
        u.rate = 0.45
        synth.stopSpeaking(at: .immediate)
        synth.speak(u)
    }
}
