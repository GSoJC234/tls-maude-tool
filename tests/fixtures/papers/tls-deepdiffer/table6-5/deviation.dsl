BehaviorDeviationSpecification:
  - BehaviorId: interpretShortSessionIdAsCachedResume
    Conditions: ruleLabel = processClientHelloV2 and node = server
    Modifications: setF(resumedSession, true) and maude("setF(@masterSecret, av[zeroNonce])")
