BehaviorDeviationSpecification:
  - BehaviorId: skipExpectedMessage
    Parameters: $msgType : TLSMsgType
    Conditions: event = send and ruleMsgType = $msgType
    Modifications: skip
