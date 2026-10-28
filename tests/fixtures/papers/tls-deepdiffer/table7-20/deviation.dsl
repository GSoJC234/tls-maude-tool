BehaviorDeviationSpecification:
  // The tester profile supplies the oversized SignatureAlgorithms list.
  // Original BehaviorId: rejectOversizedSignatureAlgorithms
  - BehaviorId: deviation1
    Conditions: ruleLabel = processClientHello and node = server
    Modifications: setF(serverState, maude("V2S-ERROR"))
