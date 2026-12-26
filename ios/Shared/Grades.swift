import Foundation

func number(_ value: Double?, _ precision: Int = 1) -> String {
  guard let value else { return "–" }
  return value.formatted(
    .number.locale(Locale(identifier: "de_DE")).precision(.fractionLength(precision)))
}

struct Mark: Codable, Identifiable {
  var id = UUID().uuidString
  var subjectId: String
  var type: String
  var value: Double
  var halfYear: String
  var timestamp = Int64(Date.now.timeIntervalSince1970 * 1000)
  var weightPercent: Double? = 0.5
}

func average(_ pairs: [(Double, Double)]) -> Double? {
  let total = pairs.reduce(0.0) { $0 + $1.1 }
  guard total > 0 else { return nil }
  return pairs.reduce(0.0) { $0 + $1.0 * $1.1 } / total
}

struct Subject: Codable, Identifiable {
  var id = UUID().uuidString
  var untisSubjectId: Int?
  var name: String
  var teacherName: String?
  var scale: String? = "POINTS_15"
  var examSlot: String? = "NONE"
  var writtenPercentH1: Double? = 0.4
  var writtenPercentH2: Double? = 0.4
  var weight: Double? = 1
  var overrideH1: Double?
  var overrideH2: Double?
  var finaleOverride: Double?
  var iconId: String?

  func manual(_ part: String) -> Double? {
    switch part {
    case "H1": overrideH1
    case "H2": overrideH2
    default: finaleOverride
    }
  }

  func written(_ part: String) -> Double {
    (part == "H1" ? writtenPercentH1 : writtenPercentH2) ?? 0.4
  }

  func result(_ marks: [Mark], _ part: String, raw: Bool = false) -> Double? {
    if !raw, let mark = manual(part) { return mark }
    if part == "Ende" {
      let halves = ["H1", "H2"].compactMap { result(marks, $0, raw: raw) }
      return average(halves.map { ($0, 1) })
    }
    let items = marks.filter { $0.subjectId == id && $0.halfYear == part }
    func mean(_ type: String) -> Double? {
      let group = items.filter { $0.type == type }
      return average(group.map { ($0.value, $0.weightPercent ?? 0.5) })
        ?? average(group.map { ($0.value, 1) })
    }
    let w = mean("WRITTEN")
    let o = mean("ORAL")
    guard let w, let o else { return w ?? o }
    return w * written(part) + o * (1 - written(part))
  }
}

struct SchoolYear: Codable {
  var subjects: [Subject] = []
  var entries: [Mark] = []
  var config: [String: String] = [:]
  var entryHalf = "H1"

  enum CodingKeys: String, CodingKey { case subjects, entries, config, entryHalf }
  init() {}
  init(from decoder: Decoder) throws {
    let c = try decoder.container(keyedBy: CodingKeys.self)
    subjects = try c.decode([Subject].self, forKey: .subjects)
    entries = try c.decode([Mark].self, forKey: .entries).sorted { $0.timestamp < $1.timestamp }
    entryHalf = try c.decodeIfPresent(String.self, forKey: .entryHalf) ?? "H1"
  }

  func score(_ part: String) -> Double? {
    average(
      subjects.compactMap { subject -> (Double, Double)? in
        guard let value = subject.result(entries, part) else { return nil }
        return (value, subject.weight ?? 1)
      })
  }

  mutating func merge(_ other: SchoolYear) {
    for var subject in other.subjects {
      let source = subject.id
      if let index = subjects.firstIndex(where: {
        ($0.untisSubjectId != nil && $0.untisSubjectId == subject.untisSubjectId)
          || $0.name.caseInsensitiveCompare(subject.name) == .orderedSame
      }) {
        subject.id = subjects[index].id
        subjects[index] = subject
        entries.removeAll { $0.subjectId == subject.id }
      } else {
        subject.id = UUID().uuidString
        subjects.append(subject)
      }
      for var mark in other.entries where mark.subjectId == source {
        mark.id = UUID().uuidString
        mark.subjectId = subject.id
        entries.append(mark)
      }
    }
  }
}

struct Book: Codable {
  var activeYear = 13
  var years: [String: SchoolYear] = [:]
  var current: SchoolYear {
    get { years[String(activeYear)] ?? SchoolYear() }
    set { years[String(activeYear)] = newValue }
  }

  static var file: URL {
    let folder =
      FileManager.default.containerURL(
        forSecurityApplicationGroupIdentifier: "group.de.einskomma.grades")
      ?? URL.documentsDirectory
    return folder.appendingPathComponent("noten.json")
  }

  static func read(_ data: Data, year: Int) throws -> Book {
    guard data.count <= 5_000_000,
      var root = try JSONSerialization.jsonObject(with: data) as? [String: Any]
    else { throw CocoaError(.fileReadCorruptFile) }
    if root["years"] == nil { root = ["activeYear": year, "years": [String(year): root]] }
    guard var years = root["years"] as? [String: Any] else {
      throw CocoaError(.fileReadCorruptFile)
    }
    for (key, value) in years {
      guard var item = value as? [String: Any], var subjects = item["subjects"] as? [[String: Any]]
      else { throw CocoaError(.fileReadCorruptFile) }
      for i in subjects.indices {
        if let p = subjects[i]["writtenPercent"] {
          subjects[i]["writtenPercentH1"] = p
          subjects[i]["writtenPercentH2"] = p
        }
        if subjects[i]["overrideActive"] as? Bool == true {
          subjects[i]["overrideH1"] = subjects[i]["overrideValue"]
          subjects[i]["overrideH2"] = subjects[i]["overrideValue"]
        }
      }
      item["subjects"] = subjects
      years[key] = item
    }
    root["years"] = years
    let book = try JSONDecoder().decode(
      Book.self, from: JSONSerialization.data(withJSONObject: root))
    guard (11...13).contains(book.activeYear) else { throw CocoaError(.fileReadCorruptFile) }
    for (key, item) in book.years {
      let ids = Set(item.subjects.map(\.id))
      var groups = [String: Int]()
      guard ["11", "12", "13"].contains(key), ids.count == item.subjects.count, ids.count <= 300,
        ["H1", "H2"].contains(item.entryHalf),
        Set(item.entries.map(\.id)).count == item.entries.count
      else { throw CocoaError(.fileReadCorruptFile) }
      for s in item.subjects {
        guard !s.name.isEmpty, s.name.count <= 150, (s.teacherName?.count ?? 0) <= 150,
          (0...2).contains(s.weight ?? 1), (0...1).contains(s.written("H1")),
          (0...1).contains(s.written("H2")),
          [s.overrideH1, s.overrideH2, s.finaleOverride].compactMap({ $0 }).allSatisfy({
            (0...15).contains($0)
          })
        else { throw CocoaError(.fileReadCorruptFile) }
      }
      for e in item.entries {
        let key = e.subjectId + e.type + e.halfYear
        groups[key, default: 0] += 1
        guard ids.contains(e.subjectId), ["H1", "H2"].contains(e.halfYear),
          ["ORAL", "WRITTEN"].contains(e.type),
          groups[key, default: 0] <= 2, (0...15).contains(e.value),
          (0...1).contains(e.weightPercent ?? 0.5)
        else { throw CocoaError(.fileReadCorruptFile) }
      }
    }
    return book
  }
}
