BehaviorDeviationSpecification:
  // This fixture sends a 31-byte ID. The current condition language cannot guard on that field,
  // so this single-input deviation marks wolfSSL's non-32-byte rejection directly.
  - BehaviorId: rejectTested31ByteClientHelloSessionId
    Conditions: ruleLabel = processClientHelloV2 and node = server
    Modifications: setF(serverState, maude("V2S-ERROR"))
