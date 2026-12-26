import AppIntents
import SwiftUI
import WidgetKit

struct GradeOptions: WidgetConfigurationIntent {
  static var title: LocalizedStringResource = "Notenübersicht"
  @Parameter(title: "Jahrgang", default: 13, inclusiveRange: (11, 13)) var year: Int
}

struct Snapshot: TimelineEntry {
  let date = Date()
  let year: Int
  let data: SchoolYear
}

struct Provider: AppIntentTimelineProvider {
  func placeholder(in context: Context) -> Snapshot { Snapshot(year: 13, data: SchoolYear()) }
  func snapshot(for configuration: GradeOptions, in context: Context) async -> Snapshot {
    let book = try? Book.read(Data(contentsOf: Book.file), year: configuration.year)
    return Snapshot(
      year: configuration.year, data: book?.years[String(configuration.year)] ?? SchoolYear())
  }
  func timeline(for configuration: GradeOptions, in context: Context) async -> Timeline<Snapshot> {
    let current = await snapshot(for: configuration, in: context)
    return Timeline(entries: [current], policy: .never)
  }
}

struct Panel: View {
  let item: Snapshot
  @Environment(\.widgetFamily) var family
  var body: some View {
    let half = "Ende"
    let score = item.data.score(half)
    HStack {
      VStack(alignment: .leading) {
        Text("Jg. \(item.year) · Jahr").font(.caption.bold())
        Text(number(score)).font(.system(.largeTitle, design: .rounded, weight: .bold))
        Text("Note \(number(score.map { (17-$0)/3 },2))").font(.caption)
      }
      if family == .systemSmall {
        VStack(alignment: .leading) {
          Text("H1").font(.caption2)
          Text(number(item.data.score("H1"))).bold()
          Text("H2").font(.caption2)
          Text(number(item.data.score("H2"))).bold()
        }.font(.caption)
      } else {
        Spacer()
        VStack {
          Text("H1  " + number(item.data.score("H1")) + "    H2  " + number(item.data.score("H2")))
            .font(.caption.bold())
          ForEach(item.data.subjects.prefix(family == .systemLarge ? 10 : 4)) { subject in
            HStack {
              Text(subject.name).lineLimit(1)
              Spacer()
              Text(number(subject.result(item.data.entries, half))).bold()
            }.font(.caption)
          }
        }.padding(.leading)
      }
    }.foregroundStyle(.white).privacySensitive()
      .containerBackground(for: .widget) {
        LinearGradient(
          colors: [.indigo, .blue], startPoint: .topLeading, endPoint: .bottomTrailing)
      }
  }
}

@main
struct GradesWidget: Widget {
  var body: some WidgetConfiguration {
    AppIntentConfiguration(kind: "EinsKommaGrades", intent: GradeOptions.self, provider: Provider())
    { item in
      Panel(item: item)
    }.configurationDisplayName("EinsKomma").description("Punkte und Noten im aktuellen Halbjahr.")
      .supportedFamilies([.systemSmall, .systemMedium, .systemLarge])
  }
}
