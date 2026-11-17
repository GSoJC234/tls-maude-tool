BehaviorDeviationSpecification:
  - BehaviorId: addUnexpectedExtension
    Parameters: $extField : ExtensionField, $extValue : #getType($extField), $msgType : TLSMsgType
    Conditions: event = send and ruleMsgType = $msgType
    Modifications: add($extField, $extValue)
  - BehaviorId: removeNecessaryExtension
    Parameters: $extField : ExtensionField, $msgType : TLSMsgType
    Conditions: event = send and ruleMsgType = $msgType
    Modifications: remove($extField)
  - BehaviorId: changeMessageFieldValues
    Parameters: $msgField : MessageField, $msgValue : #getType($msgField), $msgType : TLSMsgType
    Conditions: event = send and ruleMsgType = $msgType
    Modifications: setM($msgField, $msgValue)
  - BehaviorId: skipExpectedMessage
    Parameters: $msgType : TLSMsgType
    Conditions: event = send and ruleMsgType = $msgType
    Modifications: skip()
  - BehaviorId: injectMessage
    Parameters: $msgType : InjectMessageType
    Conditions: ruleLabel = injectClient or ruleLabel = injectServer
    Modifications: inject($msgType)
