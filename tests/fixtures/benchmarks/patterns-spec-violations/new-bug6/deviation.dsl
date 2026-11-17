BehaviorDeviationSpecification:
  - BehaviorId: skipExpectedMessage1
    Parameters: $msgType : TLSMsgType
    Conditions: event = send and ruleMsgType = $msgType
    Modifications: skip
  - BehaviorId: skipExpectedMessage2
    Parameters: $msgType : TLSMsgType
    Conditions: event = send and ruleMsgType = $msgType
    Modifications: skip
