BehaviorDeviationSpecification:
  // The tester profile supplies the oversized CipherSuites list.
  // Original BehaviorId: rejectOversizedCipherSuites
  - BehaviorId: deviation1
    Conditions: ruleLabel = processClientHello and node = server
    Modifications: setF(serverState, maude("V2S-ERROR"))
