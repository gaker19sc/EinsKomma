#if targetEnvironment(simulator)
  import Foundation

  func checkGrades() {
    let output = FileManager.default.temporaryDirectory.appendingPathComponent("check.txt")
    do {
      guard let url = Bundle.main.url(forResource: "Beispiel", withExtension: "json") else {
        throw CocoaError(.fileNoSuchFile)
      }
      let sample = try Book.read(Data(contentsOf: url), year: 12)
      var year = sample.current
      let actual = ["H1", "H2", "Ende"].map { year.score($0) ?? -1 }
      var result = "Schnitte \(actual)"
      // Geschichte: 15 schriftlich, 14 mündlich, also 14,4 Punkte.
      let expected = [77.4 / 6, 14.0, 78.1 / 6]
      if zip(actual, expected).allSatisfy({ abs($0.0 - $0.1) < 0.00001 }) {
        result += " OK"
      }
      let encoded = try JSONEncoder().encode(year)
      let copy = try Book.read(encoded, year: 11)
      year.merge(copy.current)
      if year.entries.count == 12 && year.subjects.count == 6 { result += " JSON OK" }
      year.subjects[0].overrideH1 = 10
      if year.subjects[0].result(year.entries, "Ende") == 12 { result += " Halbjahr OK" }
      year.subjects[0].finaleOverride = 15
      if year.subjects[0].result(year.entries, "Ende") == 15 { result += " Ende OK" }
      if report(sample).starts(with: Data("%PDF".utf8)) { result += " PDF OK" }
      try result.write(to: output, atomically: true, encoding: .utf8)
    } catch { try? "Fehler: \(error)".write(to: output, atomically: true, encoding: .utf8) }
  }
#endif
