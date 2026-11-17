BehaviorDeviationSpecification:
  - BehaviorId: changeMessageFieldValues
    Parameters: $msgField : MessageField, $msgValue : #getType($msgField), $msgType : TLSMsgType
    Conditions: event = send and ruleMsgType = $msgType
    Modifications: setM($msgField, $msgValue)
