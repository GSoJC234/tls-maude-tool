BehaviorDeviationSpecification:
  - BehaviorId: resumeAfterContextClear
    Conditions: ruleLabel = processClientHelloV3 and node = server and nthHandshake = 2
    Modifications: setF(resumedSession, true)
