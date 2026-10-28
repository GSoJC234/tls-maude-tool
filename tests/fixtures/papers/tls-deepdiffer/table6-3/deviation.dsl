BehaviorDeviationSpecification:
  // Original BehaviorId: sendEarlyClientChangeCipherSpec
  - BehaviorId: deviation1
    Conditions: ruleLabel = processServerHelloDoneV2 and node = client
    Modifications: inject(tls-12-change-cipher-spec)
  // Original BehaviorId: acceptInjectedChangeCipherSpec
  - BehaviorId: deviation2
    Conditions: event = receive and ruleMsgType = change_cipher_spec and node = server
    Modifications: setF(serverState, maude("V2S-CT-KEY-X")) and maude("setF(@masterSecret, av[zeroNonce])")
