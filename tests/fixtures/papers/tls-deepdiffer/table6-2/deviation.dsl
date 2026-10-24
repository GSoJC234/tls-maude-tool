BehaviorDeviationSpecification:
  - BehaviorId: crashWhileWritingAlert
    Conditions: event = send and ruleMsgType = alert and node = server
    Modifications: setF(serverState, maude("V2S-ERROR"))
