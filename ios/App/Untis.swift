import CryptoKit
import Foundation
import Security

enum Failure: LocalizedError {
  case message(String)
  var errorDescription: String? {
    switch self {
    case .message(let text): text
    }
  }
}

final class NoRedirect: NSObject, URLSessionTaskDelegate {
  func urlSession(
    _ session: URLSession, task: URLSessionTask,
    willPerformHTTPRedirection response: HTTPURLResponse, newRequest request: URLRequest,
    completionHandler: @escaping (URLRequest?) -> Void
  ) {
    completionHandler(nil)
  }
}

struct Account: Codable {
  let host: String
  let school: String
  let user: String
  var key: String

  static var query: [String: Any] {
    [
      kSecClass as String: kSecClassGenericPassword,
      kSecAttrService as String: "de.einskomma.webuntis", kSecAttrAccount as String: "session",
    ]
  }

  static func load() -> Account? {
    var query = Self.query
    query[kSecReturnData as String] = true
    var item: CFTypeRef?
    guard SecItemCopyMatching(query as CFDictionary, &item) == errSecSuccess,
      let bytes = item as? Data
    else { return nil }
    return try? JSONDecoder().decode(Self.self, from: bytes)
  }

  static func logout() throws {
    let status = SecItemDelete(query as CFDictionary)
    guard status == errSecSuccess || status == errSecItemNotFound else {
      throw Failure.message("Abmelden fehlgeschlagen.")
    }
  }

  func save() throws {
    var request = Self.query
    request[kSecValueData as String] = try JSONEncoder().encode(self)
    request[kSecAttrAccessible as String] = kSecAttrAccessibleWhenUnlockedThisDeviceOnly
    guard SecItemAdd(request as CFDictionary, nil) == errSecSuccess else {
      throw Failure.message("Kurse geladen. Der Schlüsselbund konnte die Anmeldung nicht sichern.")
    }
  }

  typealias Object = [String: Any]
  func call(_ method: String, _ params: Object) async throws -> Any {
    let search = method == "searchSchool"
    guard host.hasSuffix(".webuntis.com"),
      host.utf8.allSatisfy({
        (97...122).contains($0) || (48...57).contains($0) || $0 == 45 || $0 == 46
      })
    else {
      throw Failure.message("Unzulässiger Schulserver.")
    }
    var url = URLComponents()
    url.scheme = "https"
    url.host = host
    url.path = search ? "/schoolquery2" : "/WebUntis/jsonrpc_intern.do"
    if !search { url.queryItems = [URLQueryItem(name: "school", value: school)] }
    guard let endpoint = url.url else { throw URLError(.badURL) }
    var request = URLRequest(url: endpoint, timeoutInterval: 25)
    request.httpMethod = "POST"
    request.setValue("application/json", forHTTPHeaderField: "Content-Type")
    let envelope: Object = [
      "id": "einskomma", "jsonrpc": "2.0", "method": method, "params": [params],
    ]
    request.httpBody = try JSONSerialization.data(withJSONObject: envelope)
    let session = URLSession(configuration: .ephemeral, delegate: NoRedirect(), delegateQueue: nil)
    defer { session.invalidateAndCancel() }
    let (data, response) = try await session.data(for: request)
    guard (response as? HTTPURLResponse)?.statusCode == 200, data.count < 30_000_000,
      let root = try JSONSerialization.jsonObject(with: data) as? Object
    else { throw URLError(.badServerResponse) }
    if let error = root["error"] as? Object {
      if error["code"] as? Int == -8519 {
        throw Failure.message("Bitte den zweiten Faktor eingeben.")
      }
      throw Failure.message("WebUntis hat die Anfrage abgelehnt. Prüfe Schule und Zugangsdaten.")
    }
    guard let result = root["result"] else { throw URLError(.cannotParseResponse) }
    return result
  }

  static func login(school: String, user: String, password: String, token: String, qrKey: String?)
    async throws -> Account
  {
    let search = Account(host: "schoolsearch.webuntis.com", school: school, user: user, key: "")
    let result = try await search.call("searchSchool", ["search": school]) as? Object
    let schools = result?["schools"] as? [Object] ?? []
    let matches =
      schools.count == 1
      ? schools
      : schools.filter { item in
        ["loginName", "schoolId", "displayName"].contains {
          (item[$0] as? String)?.lowercased() == school.lowercased()
        }
      }
    guard matches.count == 1, let match = matches.first else {
      throw Failure.message("Schule nicht eindeutig. Gib den genauen Schulnamen ein.")
    }
    let server =
      (match["serverUrl"] as? String).flatMap { URL(string: $0)?.host } ?? match["server"]
      as? String ?? ""
    var account = Account(
      host: server.lowercased(), school: match["loginName"] as? String ?? school, user: user,
      key: qrKey ?? "")
    if account.key.isEmpty {
      var params: Object = ["userName": user, "password": password]
      if !token.isEmpty { params["token"] = token }
      guard let secret = try await account.call("getAppSharedSecret", params) as? String else {
        throw URLError(.cannotParseResponse)
      }
      account.key = secret
    }
    return account
  }

  func auth() throws -> Object {
    var buffer = 0
    var bits = 0
    var bytes = Data()
    let alphabet = Array("ABCDEFGHIJKLMNOPQRSTUVWXYZ234567")
    for letter in key.uppercased() where letter != "=" && letter != " " {
      guard let digit = alphabet.firstIndex(of: letter) else {
        throw Failure.message("Ungültiger Untis-Schlüssel.")
      }
      buffer = (buffer << 5) | digit
      bits += 5
      if bits >= 8 {
        bits -= 8
        bytes.append(UInt8(truncatingIfNeeded: buffer >> bits))
      }
    }
    guard !bytes.isEmpty else { throw Failure.message("Untis-Schlüssel fehlt.") }
    let time = UInt64(Date.now.timeIntervalSince1970 * 1000)
    var counter = (time / 30000).bigEndian
    let digest = withUnsafeBytes(of: &counter) {
      Array(HMAC<Insecure.SHA1>.authenticationCode(for: Data($0), using: SymmetricKey(data: bytes)))
    }
    let offset = Int(digest[19] & 15)
    let otp =
      (digest[offset..<offset + 4].reduce(0) { ($0 << 8) | Int($1) } & 0x7fff_ffff) % 1_000_000
    return ["user": user, "otp": otp, "clientTime": time]
  }

  func courses() async throws -> [Subject] {
    let root =
      try await call(
        "getUserData2017",
        [
          "elementId": 0, "deviceOs": "IOS",
          "deviceOsVersion": ProcessInfo.processInfo.operatingSystemVersionString,
          "auth": try auth(),
        ]) as? Object
    guard let student = root?["userData"] as? Object, let id = student["elemId"] as? Int,
      let master = root?["masterData"] as? Object, let subjects = master["subjects"] as? [Object]
    else { throw URLError(.cannotParseResponse) }
    let today = Calendar(identifier: .gregorian).dateComponents([.year, .month], from: .now)
    let y = (today.year ?? 2026) - ((today.month ?? 8) < 8 ? 1 : 0)
    let plan =
      try await call(
        "getTimetable2017",
        [
          "id": id, "type": "STUDENT", "startDate": "\(y)-08-01", "endDate": "\(y+1)-07-31",
          "masterDataTimestamp": 0, "timetableTimestamp": 0, "auth": try auth(),
        ]) as? Object
    guard let table = plan?["timetable"] as? Object, let periods = table["periods"] as? [Object]
    else { throw URLError(.cannotParseResponse) }
    var counts = [Int: Int]()
    var teachers = [Int: [Int: Int]]()
    for period in periods {
      let elements = period["elements"] as? [Object] ?? []
      func ids(_ type: String) -> [Int] {
        elements.filter { $0["type"] as? String == type }.compactMap {
          ($0["orgId"] ?? $0["id"]) as? Int
        }.filter { $0 != 0 }
      }
      for sid in ids("SUBJECT") {
        counts[sid, default: 0] += 1
        for tid in ids("TEACHER") { teachers[sid, default: [:]][tid, default: 0] += 1 }
      }
    }
    func label(_ items: [Object], _ id: Int) -> String? {
      guard let item = items.first(where: { $0["id"] as? Int == id }) else { return nil }
      return item["longName"] as? String ?? item["name"] as? String
    }
    let staff = master["teachers"] as? [Object] ?? []
    return counts.sorted { $0.value > $1.value }.compactMap { sid, _ in
      guard let name = label(subjects, sid), !name.isEmpty else { return nil }
      let teacher = teachers[sid]?.max { $0.value < $1.value }.flatMap { label(staff, $0.key) }
      return Subject(untisSubjectId: sid, name: name, teacherName: teacher)
    }
  }
}
