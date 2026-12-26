import SwiftUI

struct Detail: View {
  @Binding var subject: Subject
  @Binding var entries: [Mark]
  let part: String
  let remove: () -> Void
  @Environment(\.dismiss) var dismiss
  @State private var edit = false
  @State private var deleting = false
  @State private var input = ""
  @State private var target: String?

  var body: some View {
    Form {
      Section {
        HStack {
          subject.badge
          VStack(alignment: .leading) {
            Text(part == "Ende" ? "Jahresnote" : (part == "H1" ? "1. Halbjahr" : "2. Halbjahr"))
            if subject.manual(part) != nil {
              Text("Berechnet: \(number(subject.result(entries,part,raw:true)))").font(.caption)
                .foregroundStyle(.secondary)
            }
          }
          Spacer()
          let score = subject.result(entries, part)
          Text(number(score)).font(.largeTitle.bold()).foregroundStyle(ink(score))
        }
        if subject.manual(part) != nil {
          Button("Festlegung entfernen", role: .destructive) { setFinal(nil) }
        } else {
          Button("Endnote festlegen") { ask("final", nil) }
        }
      }
      if part == "Ende" {
        Section("Halbjahre") {
          ForEach(["H1", "H2"], id: \.self) { half in
            LabeledContent(
              half == "H1" ? "1. Halbjahr" : "2. Halbjahr",
              value: number(subject.result(entries, half)))
          }
        }
      } else {
        category("WRITTEN", "Schriftlich")
        category("ORAL", "Mündlich")
        Section("Anteile im Halbjahr") {
          split(
            Binding(
              get: { subject.written(part) },
              set: { value in
                if part == "H1" {
                  subject.writtenPercentH1 = value
                } else {
                  subject.writtenPercentH2 = value
                }
              }), "Schriftlich", "Mündlich")
        }
      }
      Section("Einfluss auf den Schnitt") {
        Stepper(
          "Fachgewicht   \(number(subject.weight ?? 1)) ×",
          value: Binding(get: { subject.weight ?? 1 }, set: { subject.weight = $0 }), in: 0...2,
          step: 0.5)
      }
      Button("Fach löschen", role: .destructive) { deleting = true }
    }
    .navigationTitle(subject.name)
    .toolbar { Button("Bearbeiten", systemImage: "pencil") { edit = true } }
    .sheet(isPresented: $edit) { Editor(subject: subject) { subject = $0 } }
    .confirmationDialog(
      "Fach und alle Noten beider Halbjahre löschen?", isPresented: $deleting,
      titleVisibility: .visible
    ) {
      Button("Fach löschen", role: .destructive) {
        dismiss()
        remove()
      }
    }
    .alert(
      target == "final" ? "Endnote" : "Note",
      isPresented: Binding(get: { target != nil }, set: { if !$0 { target = nil } })
    ) {
      TextField("0 bis 15 Punkte", text: $input).keyboardType(.decimalPad)
      Button("Abbrechen", role: .cancel) {}
      Button("Sichern") {
        guard let target, let value = parsed else { return }
        if target == "final" {
          setFinal(value)
        } else if let i = entries.firstIndex(where: { $0.id == target }) {
          entries[i].value = value
        } else {
          entries.append(Mark(subjectId: subject.id, type: target, value: value, halfYear: part))
        }
      }.disabled(parsed == nil)
    } message: {
      Text("Gib 0 bis 15 Punkte ein. Dezimalstellen sind möglich.")
    }
  }

  var parsed: Double? {
    guard let n = Double(input.replacingOccurrences(of: ",", with: ".")), (0...15).contains(n)
    else { return nil }
    return n
  }

  func ask(_ id: String, _ value: Double?) {
    input = value.map { String($0).replacingOccurrences(of: ".", with: ",") } ?? ""
    target = id
  }

  func setFinal(_ value: Double?) {
    switch part {
    case "H1": subject.overrideH1 = value
    case "H2": subject.overrideH2 = value
    default: subject.finaleOverride = value
    }
  }

  func split(_ ratio: Binding<Double>, _ left: String, _ right: String) -> some View {
    let p = Int((ratio.wrappedValue * 100).rounded())
    return VStack {
      HStack {
        Text("\(left) \(p) %")
        Spacer()
        Text("\(right) \(100-p) %")
      }.font(.subheadline)
      Slider(value: ratio, in: 0...1, step: 0.05).accessibilityLabel(left)
    }
  }

  func category(_ type: String, _ title: String) -> some View {
    let marks = entries.filter {
      $0.subjectId == subject.id && $0.halfYear == part && $0.type == type
    }
    return Section(title) {
      ForEach(marks) { mark in
        Button {
          ask(mark.id, mark.value)
        } label: {
          HStack {
            Text("\(number(mark.value)) Punkte").foregroundStyle(ink(mark.value)).bold()
            Spacer()
            Image(systemName: "pencil")
          }
        }.swipeActions {
          Button("Löschen", role: .destructive) {
            entries.removeAll { $0.id == mark.id }
            for i in entries.indices
            where entries[i].subjectId == subject.id && entries[i].halfYear == part
              && entries[i].type == type
            {
              entries[i].weightPercent = 0.5
            }
          }
        }
      }
      if marks.count == 2 {
        split(
          Binding(
            get: { marks[0].weightPercent ?? 0.5 },
            set: { value in
              for i in entries.indices {
                if entries[i].id == marks[0].id { entries[i].weightPercent = value }
                if entries[i].id == marks[1].id { entries[i].weightPercent = 1 - value }
              }
            }), "1. Note", "2. Note")
      } else {
        Button("Note hinzufügen", systemImage: "plus.circle.fill") { ask(type, nil) }
      }
    }
  }
}
