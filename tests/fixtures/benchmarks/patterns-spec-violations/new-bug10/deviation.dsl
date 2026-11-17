BehaviorDeviationSpecification:
  - BehaviorId: addUnexpectedExtension
    Parameters: $extField : ExtensionField, $extValue : #getType($extField), $msgType : TLSMsgType
    Conditions: event = send and ruleMsgType = $msgType
    Modifications: add($extField, $extValue)
