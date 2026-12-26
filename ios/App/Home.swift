import SwiftUI
import WidgetKit

@main
struct EinsKommaApp: App {
  @State private var book = Book()
  @State private var error: String?
  @State private var ready = false
  @State private var locked = false

  var body: some Scene {
    WindowGroup {
      Home(book: $book)
        .environment(\.locale, Locale(identifier: "de_DE"))
        .disabled(locked)
        .onAppear {
          guard !ready else { return }
          #if targetEnvironment(simulator)
            if CommandLine.arguments.contains("--check-grades") {
              checkGrades()
            }
          #endif
          do {
            if FileManager.default.fileExists(atPath: Book.file.path) {
              book = try Book.read(Data(contentsOf: Book.file), year: 13)
            }
            ready = true
          } catch {
            locked = true
            self.error =
              "Die gespeicherten Noten konnten nicht gelesen werden. Die Datei bleibt geschützt."
          }
        }
        .onChange(of: try? JSONEncoder().encode(book)) { _, data in
          guard ready, let data else { return }
          do {
            var url = Book.file
            try data.write(to: url, options: [.atomic, .completeFileProtection])
            var values = URLResourceValues()
            values.isExcludedFromBackup = true
            try url.setResourceValues(values)
            WidgetCenter.shared.reloadAllTimelines()
          } catch {
            self.error = "Speichern fehlgeschlagen. Änderungen sind nur im Arbeitsspeicher."
          }
        }
        .alert("Datenspeicher", isPresented: .constant(error != nil)) {
          Button("OK") { error = nil }
        } message: {
          Text(error ?? "")
        }
    }
  }
}

let icons = [
  "calc", "book", "pen", "letter", "earth", "atom", "flask", "dna", "history", "map", "palette",
  "music", "ball", "code", "chart", "hammer", "backpack", "star", "clock", "wallet", "dumbbell",
]
let symbols = [
  "function", "book.closed.fill", "pencil", "character.book.closed", "globe.europe.africa.fill",
  "atom", "flask.fill", "dna", "building.columns.fill", "map.fill", "paintpalette.fill",
  "music.note", "soccerball", "chevron.left.forwardslash.chevron.right", "chart.bar.fill",
  "hammer.fill", "backpack.fill", "star.fill", "clock.fill", "wallet.bifold.fill", "dumbbell.fill",
]
extension Subject {
  var symbolIndex: Int {
    if let iconId, let i = icons.firstIndex(of: iconId) { return i }
    let prefixes = [
      "ma", "re", "de", "en", "geo", "ph", "ch", "bi", "ge", "po", "ku", "mu", "sp", "in", "wi",
      "we", "xx", "et", "ze", "bw", "fi",
    ]
    let key = name.lowercased()
    if ["fr", "la", "spa"].contains(where: { key.hasPrefix($0) }) { return 3 }
    return prefixes.firstIndex(where: { key.hasPrefix($0) }) ?? 16
  }
  var badge: some View {
    let color = [Color.indigo, .teal, .orange, .blue, .pink, .purple][symbolIndex % 6]
    return Image(systemName: symbols[symbolIndex]).font(.title3)
      .foregroundStyle(color).frame(width: 46, height: 46)
      .background(color.opacity(0.12), in: .rect(cornerRadius: 15))
  }
}

func ink(_ score: Double?) -> Color {
  guard let score else { return .secondary }
  return Color(hue: score / 45, saturation: 0.84, brightness: 0.74)
}

struct Summary: View {
  let year: SchoolYear
  let part: String
  var body: some View {
    let score = year.score(part)
    let count = year.subjects.filter { $0.result(year.entries, part) != nil }.count
    HStack {
      VStack(alignment: .leading, spacing: 5) {
        Text(part == "Ende" ? "Jahresschnitt" : "Halbjahresschnitt").font(.headline)
        HStack(alignment: .firstTextBaseline, spacing: 6) {
          Text(number(score)).font(.system(size: 54, weight: .bold, design: .rounded))
            .contentTransition(.numericText())
          Text("Punkte").font(.subheadline.bold())
        }
        Text(
          "Note \(number(score.map { (17 - $0) / 3 }, 2))  ·  \(count) von \(year.subjects.count) Fächern"
        )
        .font(.subheadline)
      }.minimumScaleFactor(0.7)
      Spacer()
      ZStack {
        Circle().stroke(.white.opacity(0.2), lineWidth: 9)
        Circle().trim(from: 0, to: CGFloat((score ?? 0) / 15))
          .stroke(.mint, style: StrokeStyle(lineWidth: 9, lineCap: .round)).rotationEffect(
            .degrees(-90))
        Image(systemName: "graduationcap.fill").font(.title)
      }.frame(width: 84, height: 84).accessibilityHidden(true)
    }
    .foregroundStyle(.white).padding(22)
    .background(
      LinearGradient(
        colors: [
          Color(red: 0.14, green: 0.13, blue: 0.44), .indigo,
          Color(red: 0.14, green: 0.51, blue: 0.66),
        ], startPoint: .topLeading, endPoint: .bottomTrailing), in: .rect(cornerRadius: 30))
  }
}

struct Home: View {
  @Binding var book: Book
  @State private var end = false
  @State private var adding = false
  @State private var settings = false
  @State private var example = false
  var part: String { end ? "Ende" : book.current.entryHalf }

  var body: some View {
    NavigationStack {
      ScrollView {
        VStack(spacing: 18) {
          Summary(year: book.current, part: part)
          Picker(
            "Zeitraum",
            selection: Binding(
              get: { part },
              set: {
                end = $0 == "Ende"
                if !end { book.current.entryHalf = $0 }
              })
          ) {
            Text("1. Halbjahr").tag("H1")
            Text("2. Halbjahr").tag("H2")
            Text("Ende").tag("Ende")
          }.pickerStyle(.segmented)
          if book.current.subjects.isEmpty {
            ContentUnavailableView {
              Label("Dein erstes Fach", systemImage: "books.vertical.fill")
            } description: {
              Text("Lege ein Fach an oder übernimm deinen Stundenplan aus WebUntis.")
            } actions: {
              Button("Fach anlegen") { adding = true }.buttonStyle(.glassProminent)
              Button("WebUntis & Import") { settings = true }
              Button("Beispieldaten laden") { example = true }
            }
          } else {
            HStack {
              Text("Fächer").font(.title2.bold())
              Spacer()
              Text("Punkte").foregroundStyle(.secondary).font(.subheadline)
            }
            LazyVStack(spacing: 10) {
              ForEach($book.current.subjects) { $subject in
                NavigationLink {
                  Detail(subject: $subject, entries: $book.current.entries, part: part) {
                    let id = subject.id
                    book.current.entries.removeAll { $0.subjectId == id }
                    book.current.subjects.removeAll { $0.id == id }
                  }
                } label: {
                  row(subject)
                }.buttonStyle(.plain)
              }
            }
          }
        }.padding(.horizontal, 18).padding(.bottom, 24)
      }
      .background(Color(.systemGroupedBackground))
      .navigationTitle("EinsKomma")
      .toolbar {
        ToolbarItem(placement: .topBarLeading) {
          Menu {
            Picker("Jahrgang", selection: $book.activeYear) {
              ForEach(11...13, id: \.self) { y in Text("Jahrgang \(y)").tag(y) }
            }
          } label: {
            HStack {
              Text("Jg. \(book.activeYear)")
              Image(systemName: "chevron.down").font(.caption)
            }
          }
        }
        ToolbarItemGroup(placement: .topBarTrailing) {
          Button("Einstellungen", systemImage: "gearshape") { settings = true }
          Button("Fach hinzufügen", systemImage: "plus") { adding = true }.disabled(
            book.current.subjects.count >= 300)
        }
      }
      .sheet(isPresented: $adding) {
        Editor(subject: Subject(name: "")) { book.current.subjects.append($0) }
      }
      .sheet(isPresented: $settings) { Settings(book: $book) }
      .confirmationDialog(
        "Beispiel in Jahrgang \(book.activeYear) laden?", isPresented: $example,
        titleVisibility: .visible
      ) {
        Button("Sechs Beispielfächer laden") {
          if let url = Bundle.main.url(forResource: "Beispiel", withExtension: "json"),
            let demo = try? Book.read(Data(contentsOf: url), year: 12)
          {
            book.current = demo.current
            end = false
          }
        }
      }
    }
  }

  func row(_ s: Subject) -> some View {
    let score = s.result(book.current.entries, part)
    return HStack(spacing: 13) {
      s.badge
      VStack(alignment: .leading, spacing: 4) {
        Text(s.name).font(.headline)
        if let teacher = s.teacherName, !teacher.isEmpty {
          Text(teacher).font(.subheadline).foregroundStyle(.secondary)
        }
      }
      Spacer()
      if s.manual(part) != nil {
        Text("(\(number(s.result(book.current.entries,part,raw:true))))").font(.caption)
          .foregroundStyle(.secondary)
      }
      Text(number(score)).font(.system(.title3, design: .rounded, weight: .bold)).foregroundStyle(
        ink(score))
      Image(systemName: "chevron.right").font(.caption.bold()).foregroundStyle(.tertiary)
    }.padding(14).background(Color(.secondarySystemGroupedBackground), in: .rect(cornerRadius: 22))
  }
}

struct Editor: View {
  @State var subject: Subject
  var save: (Subject) -> Void
  @Environment(\.dismiss) var dismiss
  var body: some View {
    NavigationStack {
      Form {
        Section("Fach") {
          TextField("Name", text: $subject.name)
          TextField(
            "Lehrkraft (optional)",
            text: Binding(get: { subject.teacherName ?? "" }, set: { subject.teacherName = $0 }))
        }
        Section("Symbol") {
          Button("Automatisch auswählen") { subject.iconId = nil }
          LazyVGrid(columns: [GridItem(.adaptive(minimum: 48))]) {
            ForEach(icons.indices, id: \.self) { i in
              Button {
                subject.iconId = icons[i]
              } label: {
                Image(systemName: symbols[i]).frame(width: 44, height: 44)
                  .background(
                    i == subject.symbolIndex ? Color.indigo.opacity(0.18) : .clear, in: .circle)
              }.buttonStyle(.plain)
            }
          }
        }
      }.navigationTitle("Fach")
        .toolbar {
          ToolbarItem(placement: .cancellationAction) { Button("Abbrechen") { dismiss() } }
          ToolbarItem(placement: .confirmationAction) {
            Button("Sichern") {
              subject.name = subject.name.trimmingCharacters(in: .whitespacesAndNewlines)
              save(subject)
              dismiss()
            }.disabled(
              subject.name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                || subject.name.count > 150 || (subject.teacherName?.count ?? 0) > 150)
          }
        }
    }
  }
}
