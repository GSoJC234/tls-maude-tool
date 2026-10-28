BehaviorDeviationSpecification:
  // Original BehaviorId: makeClientHelloExtensionLengthTooLarge
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientHello and node = client
    Modifications: setM(extensionLen, larger)
  // Original BehaviorId: alertPathFailureInAffectedOpenSSL
  - BehaviorId: deviation2
    Conditions: event = send and ruleMsgType = alert and node = server
    Modifications: setF(serverState, maude("V2S-ERROR"))
