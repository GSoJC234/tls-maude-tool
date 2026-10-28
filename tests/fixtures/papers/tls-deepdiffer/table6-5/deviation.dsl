BehaviorDeviationSpecification:
  // Original BehaviorId: resumeWithShortClientHelloSessionId
  - BehaviorId: deviation1
    Conditions: ruleLabel = processClientHello and node = server
    Modifications: setF(resumedSession, true) and maude("setF(@masterSecret, av[zeroNonce])")
