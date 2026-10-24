BehaviorDeviationSpecification:
  - BehaviorId: acceptInjectedChangeCipherSpec
    Conditions: event = receive and ruleMsgType = change_cipher_spec and node = server
    Modifications: setF(serverState, maude("V2S-CT-KEY-X")) and maude("setF(@masterSecret, av[zeroNonce])")
