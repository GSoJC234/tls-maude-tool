BehaviorDeviationSpecification:
  // The tester profile supplies the oversized SupportedGroups list.
  // Original BehaviorId: rejectOversizedSupportedGroups
  - BehaviorId: deviation1
    Conditions: ruleLabel = processClientHello and node = server
    Modifications: setF(serverState, maude("V2S-ERROR"))
