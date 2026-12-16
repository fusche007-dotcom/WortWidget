import SwiftUI

@main
struct WortWidgetApp: App {
    @StateObject private var store = AppStore()

    var body: some Scene {
        WindowGroup {
            TabView {
                TodayView()
                    .tabItem { Label("Слово", systemImage: "house") }
                DictionaryView()
                    .tabItem { Label("Словарь", systemImage: "list.bullet") }
                QuizView()
                    .tabItem { Label("Тренировка", systemImage: "checkmark.circle") }
                SettingsView()
                    .tabItem { Label("Настройки", systemImage: "gearshape") }
            }
            .environmentObject(store)
        }
    }
}

// MARK: - Общие элементы

struct WordTitle: View {
    let word: Word
    var size: CGFloat = 34

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: size / 4) {
            if word.isNoun {
                Text(word.article).foregroundStyle(word.articleColor)
            }
            Text(word.word)
        }
        .font(.system(size: size, weight: .bold))
        .lineLimit(1)
        .minimumScaleFactor(0.5)
    }
}

struct LevelChip: View {
    let level: String
    var body: some View {
        Text(level)
            .font(.caption.bold())
            .padding(.horizontal, 8)
            .padding(.vertical, 3)
            .background(Color.secondary.opacity(0.15), in: RoundedRectangle(cornerRadius: 8))
    }
}

struct WordCard: View {
    @EnvironmentObject var store: AppStore
    let word: Word
    var showNext = false

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                LevelChip(level: word.level)
                Text(word.genderName).font(.subheadline).foregroundStyle(.secondary)
            }
            WordTitle(word: word, size: 38)
            if !word.plural.isEmpty {
                Text("мн. ч.: \(word.pluralText)").foregroundStyle(.secondary)
            }
            Text(word.translation)
                .font(.title2.weight(.semibold))
                .foregroundStyle(.orange)
            if !word.exampleDe.isEmpty {
                Divider()
                Text(word.exampleDe).font(.title3).italic()
                    .onTapGesture { Speaker.shared.say(word.exampleDe) }
                Text(word.exampleRu).foregroundStyle(.secondary)
            }
            HStack(spacing: 16) {
                Button {
                    Speaker.shared.say(word.fullWord)
                } label: {
                    Label("Слушать", systemImage: "speaker.wave.2.fill")
                }
                .buttonStyle(.bordered)
                Button {
                    store.toggleFavorite(word)
                } label: {
                    Image(systemName: store.favorites.contains(word.id) ? "heart.fill" : "heart")
                        .foregroundStyle(store.favorites.contains(word.id) ? Color.red : Color.secondary)
                }
                .accessibilityLabel("В избранное")
                Button {
                    store.toggleLearned(word)
                } label: {
                    Image(systemName: store.learned.contains(word.id) ? "checkmark.circle.fill" : "checkmark.circle")
                        .foregroundStyle(store.learned.contains(word.id) ? Color.green : Color.secondary)
                }
                .accessibilityLabel("Выучено")
                Spacer()
                if showNext {
                    Button {
                        store.next()
                    } label: {
                        Image(systemName: "arrow.right")
                            .font(.title3.bold())
                            .frame(width: 48, height: 48)
                    }
                    .buttonStyle(.borderedProminent)
                    .clipShape(Circle())
                    .accessibilityLabel("Следующее слово")
                }
            }
            .font(.title3)
        }
        .padding(24)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: 28))
    }
}

// MARK: - Слово

struct TodayView: View {
    @EnvironmentObject var store: AppStore

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    Text("Немецкий язык · бесплатно и без рекламы")
                        .foregroundStyle(.secondary)
                    if let w = store.current {
                        WordCard(word: w, showNext: true)
                    }
                    HStack(spacing: 8) {
                        stat("\(store.learned.count) / \(store.words.count)", "Выучено")
                        stat("\(store.seen)", "Просмотрено")
                        stat(store.quizTotal == 0 ? "—" : "\(store.quizCorrect * 100 / store.quizTotal)%", "Тренировка")
                    }
                    VStack(alignment: .leading, spacing: 6) {
                        Text("Цвет артикля").bold()
                        HStack(spacing: 16) {
                            Text("der — м. р.").foregroundStyle(Word.color(for: "der"))
                            Text("die — ж. р.").foregroundStyle(Word.color(for: "die"))
                            Text("das — ср. р.").foregroundStyle(Word.color(for: "das"))
                        }
                        .font(.subheadline.weight(.semibold))
                    }
                    .padding(16)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: 20))
                    VStack(alignment: .leading, spacing: 6) {
                        Text("Слово на экране блокировки").bold()
                        Text("Удерживайте палец на экране блокировки → «Настроить» → экран блокировки → нажмите на поле виджетов → Wort Widget. Новое слово появляется каждые 4 часа, кнопка → на виджете рабочего стола показывает следующее.")
                            .foregroundStyle(.secondary)
                    }
                    .padding(16)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: 20))
                }
                .padding()
            }
            .navigationTitle("Wort Widget")
        }
    }

    private func stat(_ value: String, _ label: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(value).font(.title3.bold()).lineLimit(1).minimumScaleFactor(0.6)
            Text(label).font(.caption).foregroundStyle(.secondary)
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: 16))
    }
}

// MARK: - Словарь

struct DictionaryView: View {
    @EnvironmentObject var store: AppStore
    @State private var query = ""
    @State private var level = "all"
    @State private var onlyFavorites = false
    @State private var hideLearned = false

    private var filtered: [Word] {
        let q = query.trimmingCharacters(in: .whitespaces).lowercased()
        return store.words.filter { w in
            (level == "all" || w.level == level)
                && (!onlyFavorites || store.favorites.contains(w.id))
                && (!hideLearned || !store.learned.contains(w.id))
                && (q.isEmpty || w.fullWord.lowercased().contains(q) || w.translation.lowercased().contains(q))
        }
    }

    var body: some View {
        NavigationStack {
            List {
                Section {
                    Picker("Уровень", selection: $level) {
                        Text("Все").tag("all")
                        ForEach(WordStore.levels, id: \.self) { Text($0).tag($0) }
                    }
                    .pickerStyle(.segmented)
                    Toggle("Только избранное", isOn: $onlyFavorites)
                    Toggle("Скрыть выученные", isOn: $hideLearned)
                }
                Section("\(filtered.count) слов") {
                    ForEach(filtered) { w in
                        NavigationLink(value: w) {
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    WordTitle(word: w, size: 19)
                                    Text(w.translation).foregroundStyle(.secondary).lineLimit(1)
                                }
                                Spacer()
                                if store.learned.contains(w.id) {
                                    Image(systemName: "checkmark.circle.fill").foregroundStyle(.green)
                                }
                                if store.favorites.contains(w.id) {
                                    Image(systemName: "heart.fill").foregroundStyle(.red)
                                }
                                LevelChip(level: w.level)
                            }
                        }
                    }
                }
            }
            .searchable(text: $query, prompt: "Hund или собака")
            .navigationTitle("Словарь")
            .navigationDestination(for: Word.self) { w in
                ScrollView { WordCard(word: w).padding() }
                    .navigationTitle(w.fullWord)
                    .navigationBarTitleDisplayMode(.inline)
            }
        }
    }
}

// MARK: - Тренировка

struct QuizView: View {
    @EnvironmentObject var store: AppStore
    @State private var mode: QuizMode = .deRu
    @State private var question: Question?
    @State private var picked: String?
    @State private var streak = 0

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 12) {
                    Picker("Режим", selection: $mode) {
                        ForEach(QuizMode.allCases) { Text($0.rawValue).tag($0) }
                    }
                    .pickerStyle(.segmented)
                    Text("Серия: \(streak) · рекорд: \(store.bestStreak)")
                        .foregroundStyle(.secondary)
                    if let q = question {
                        card(q)
                        ForEach(q.options, id: \.self) { option in
                            optionButton(option, q)
                        }
                        if let p = picked {
                            feedback(ok: p == q.answer, q)
                        }
                    } else {
                        Text("Недостаточно слов — включите больше уровней в настройках.")
                            .padding()
                    }
                }
                .padding()
            }
            .navigationTitle("Тренировка")
        }
        .onAppear { if question == nil { newQuestion() } }
        .onChange(of: mode) { _, _ in newQuestion() }
    }

    private func newQuestion() {
        picked = nil
        question = store.question(mode)
    }

    private func card(_ q: Question) -> some View {
        VStack(spacing: 8) {
            LevelChip(level: q.word.level)
            switch mode {
            case .deRu:
                Text("Как переводится?").foregroundStyle(.secondary)
                WordTitle(word: q.word, size: 32)
            case .ruDe:
                Text("Как сказать по-немецки?").foregroundStyle(.secondary)
                Text(q.word.translation).font(.title.bold()).multilineTextAlignment(.center)
            case .article:
                Text("Какой артикль?").foregroundStyle(.secondary)
                Text("___ \(q.word.word)").font(.largeTitle.bold()).lineLimit(1).minimumScaleFactor(0.5)
                Text(q.word.translation).foregroundStyle(.secondary)
            }
            if mode != .ruDe || picked != nil {
                Button {
                    Speaker.shared.say(q.word.fullWord)
                } label: {
                    Label("Слушать", systemImage: "speaker.wave.2.fill")
                }
            }
        }
        .padding(24)
        .frame(maxWidth: .infinity)
        .background(Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: 28))
    }

    private func optionButton(_ option: String, _ q: Question) -> some View {
        let isAnswer = option == q.answer
        let fill: Color = picked == nil ? .clear : isAnswer ? .green.opacity(0.2) : option == picked ? .red.opacity(0.2) : .clear
        return Button {
            guard picked == nil else { return }
            picked = option
            streak = isAnswer ? streak + 1 : 0
            store.quizTotal += 1
            if isAnswer { store.quizCorrect += 1 }
            if streak > store.bestStreak { store.bestStreak = streak }
        } label: {
            Text(option)
                .font(.headline)
                .foregroundStyle(mode == .article ? Word.color(for: option) : Color.primary)
                .frame(maxWidth: .infinity, minHeight: 52)
                .background(fill, in: RoundedRectangle(cornerRadius: 16))
                .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color.secondary.opacity(0.4)))
        }
        .buttonStyle(.plain)
    }

    private func feedback(ok: Bool, _ q: Question) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(ok ? "Richtig! Верно 🎉" : "Неверно. Правильно: \(q.answer)")
                .bold()
                .foregroundStyle(ok ? Color.green : Color.red)
            Text(q.word.exampleDe).italic()
            Text(q.word.exampleRu).foregroundStyle(.secondary)
            HStack {
                Button("Дальше") { newQuestion() }
                    .buttonStyle(.borderedProminent)
                if !ok && !store.favorites.contains(q.word.id) {
                    Button("♥ Повторить позже") { store.toggleFavorite(q.word) }
                        .buttonStyle(.bordered)
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

// MARK: - Настройки

struct SettingsView: View {
    @EnvironmentObject var store: AppStore
    @State private var confirmReset = false

    var body: some View {
        NavigationStack {
            Form {
                Section("Уровни слов в приложении") {
                    ForEach(WordStore.levels, id: \.self) { level in
                        Toggle(isOn: Binding(get: { store.levels.contains(level) },
                                             set: { _ in store.toggleLevel(level) })) {
                            HStack {
                                Text("\(level) — \(levelName(level))")
                                Spacer()
                                Text("\(store.words.filter { $0.level == level }.count)").foregroundStyle(.secondary)
                            }
                        }
                    }
                }
                Section("Виджет") {
                    Text("Виджет показывает слова всех уровней и меняет их каждые 4 часа. Он работает отдельно от приложения, поэтому отметки «выучено» не учитывает.")
                        .foregroundStyle(.secondary)
                }
                Section("Прогресс") {
                    Text("Выучено: \(store.learned.count) · в избранном: \(store.favorites.count) · ответов: \(store.quizTotal)")
                    Button("Сбросить прогресс", role: .destructive) { confirmReset = true }
                }
                Section("О приложении") {
                    Text("Wort Widget — бесплатное приложение для изучения немецких слов. Без рекламы и без интернета: всё хранится только на телефоне. Озвучка — встроенный голос iOS (Настройки → Универсальный доступ → Устный контент → Голоса → Немецкий).")
                        .foregroundStyle(.secondary)
                }
            }
            .navigationTitle("Настройки")
            .confirmationDialog("Сбросить прогресс?", isPresented: $confirmReset, titleVisibility: .visible) {
                Button("Сбросить", role: .destructive) { store.resetProgress() }
            }
        }
    }

    private func levelName(_ level: String) -> String {
        switch level {
        case "A1": return "начальный"
        case "A2": return "элементарный"
        case "B1": return "средний"
        case "B2": return "выше среднего"
        default: return ""
        }
    }
}
