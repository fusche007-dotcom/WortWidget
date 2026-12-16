import WidgetKit
import SwiftUI
import AppIntents

/// Кнопка «Дальше» прямо на виджете (iOS 17+).
struct NextWordIntent: AppIntent {
    static var title: LocalizedStringResource = "Следующее слово"

    func perform() async throws -> some IntentResult {
        let d = UserDefaults.standard
        d.set(d.integer(forKey: WordPicker.skipKey) + 1, forKey: WordPicker.skipKey)
        return .result()
    }
}

struct WordEntry: TimelineEntry {
    let date: Date
    let word: Word
}

struct WordProvider: TimelineProvider {
    func placeholder(in context: Context) -> WordEntry {
        WordEntry(date: Date(), word: Word.sample)
    }

    func getSnapshot(in context: Context, completion: @escaping (WordEntry) -> Void) {
        let now = Date()
        completion(WordEntry(date: now, word: WordPicker.word(at: now)))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<WordEntry>) -> Void) {
        let now = Date()
        var entries = [WordEntry(date: now, word: WordPicker.word(at: now))]
        var next = WordPicker.nextSlotStart(after: now)
        for _ in 0..<6 {
            entries.append(WordEntry(date: next, word: WordPicker.word(at: next)))
            next = next.addingTimeInterval(WordPicker.slot)
        }
        completion(Timeline(entries: entries, policy: .atEnd))
    }
}

struct ArticleChip: View {
    let word: Word
    var font: Font = .caption.bold()

    var body: some View {
        Text(word.isNoun ? word.article : word.level)
            .font(font)
            .foregroundStyle(.white)
            .padding(.horizontal, 6)
            .padding(.vertical, 2)
            .background(word.isNoun ? word.articleColor : Color.gray, in: RoundedRectangle(cornerRadius: 6))
    }
}

struct NextButton: View {
    var body: some View {
        Button(intent: NextWordIntent()) {
            Image(systemName: "arrow.right")
                .font(.footnote.bold())
                .frame(width: 28, height: 28)
                .background(Color.secondary.opacity(0.15), in: Circle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Следующее слово")
    }
}

struct WordWidgetView: View {
    @Environment(\.widgetFamily) private var family
    let entry: WordEntry

    private var w: Word { entry.word }

    var body: some View {
        switch family {
        case .accessoryInline:
            Text(inlineText)
        case .accessoryCircular:
            ZStack {
                AccessoryWidgetBackground()
                VStack(spacing: 0) {
                    Image(systemName: "book.fill").font(.caption2)
                    Text(w.isNoun ? w.article : w.level)
                        .font(.headline)
                        .minimumScaleFactor(0.6)
                        .lineLimit(1)
                }
            }
        case .accessoryRectangular:
            VStack(alignment: .leading, spacing: 0) {
                Text(w.fullWord).font(.headline).lineLimit(1).minimumScaleFactor(0.6)
                Text(w.shortTranslation).lineLimit(1).minimumScaleFactor(0.6)
                Text(w.plural.isEmpty ? "Немецкий · \(w.level)" : "мн. ч. \(w.pluralText)")
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        case .systemSmall:
            small
        case .systemMedium:
            medium
        default:
            large
        }
    }

    private var inlineText: String {
        let s = "\(w.fullWord) — \(w.shortTranslation)"
        return s.count <= 24 ? s : w.fullWord
    }

    private var small: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack {
                ArticleChip(word: w)
                Spacer()
                NextButton()
            }
            Spacer(minLength: 0)
            Text(w.word)
                .font(.title2.bold())
                .lineLimit(1)
                .minimumScaleFactor(0.5)
            Text(w.shortTranslation)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(.secondary)
                .lineLimit(2)
        }
    }

    private var medium: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack(alignment: .center, spacing: 8) {
                ArticleChip(word: w, font: .subheadline.bold())
                Text(w.word)
                    .font(.title.bold())
                    .lineLimit(1)
                    .minimumScaleFactor(0.5)
                Spacer(minLength: 0)
                NextButton()
            }
            Text(w.translation)
                .font(.headline)
                .foregroundStyle(.orange)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
            Spacer(minLength: 0)
            Text(w.exampleDe)
                .font(.subheadline)
                .lineLimit(2)
                .minimumScaleFactor(0.8)
            Text(w.exampleRu)
                .font(.caption)
                .foregroundStyle(.secondary)
                .lineLimit(1)
                .minimumScaleFactor(0.8)
        }
    }

    private var large: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text("Немецкий · \(w.level)").font(.subheadline).foregroundStyle(.secondary)
                Spacer()
                NextButton()
            }
            HStack(alignment: .center, spacing: 10) {
                ArticleChip(word: w, font: .title3.bold())
                Text(w.word)
                    .font(.largeTitle.bold())
                    .lineLimit(1)
                    .minimumScaleFactor(0.5)
            }
            Text(w.plural.isEmpty ? w.genderName : "\(w.genderName) · мн. ч. \(w.pluralText)")
                .font(.subheadline)
                .foregroundStyle(.secondary)
            Text(w.translation)
                .font(.title3.weight(.semibold))
                .foregroundStyle(.orange)
                .lineLimit(2)
            Spacer(minLength: 0)
            VStack(alignment: .leading, spacing: 4) {
                Text(w.exampleDe).font(.body.weight(.semibold)).lineLimit(3)
                Text(w.exampleRu).font(.subheadline).foregroundStyle(.secondary).lineLimit(3)
            }
            .padding(12)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Color.secondary.opacity(0.12), in: RoundedRectangle(cornerRadius: 14))
            HStack(spacing: 12) {
                Text("der").foregroundStyle(Word.color(for: "der"))
                Text("die").foregroundStyle(Word.color(for: "die"))
                Text("das").foregroundStyle(Word.color(for: "das"))
                Spacer()
                Text("новое слово каждые 4 ч").foregroundStyle(.secondary)
            }
            .font(.caption.bold())
        }
    }
}

struct WortWordWidget: Widget {
    let kind = "WortWordWidget"

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: kind, provider: WordProvider()) { entry in
            WordWidgetView(entry: entry)
                .containerBackground(for: .widget) { Color(uiColor: .systemBackground) }
        }
        .configurationDisplayName("Немецкое слово")
        .description("Немецкое слово с артиклем, переводом и примером.")
        .supportedFamilies([.systemSmall, .systemMedium, .systemLarge,
                            .accessoryInline, .accessoryCircular, .accessoryRectangular])
    }
}

@main
struct WortWidgetBundle: WidgetBundle {
    var body: some Widget {
        WortWordWidget()
    }
}
