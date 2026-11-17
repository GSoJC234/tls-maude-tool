StateProposition [handshakeDone]: server.state = done and client.state = done
StateProposition [targetServerError]: server.state = error
StateProposition [targetClientError]: client.state = error

ActionProposition [renegotiate]: ruleLabel = renegotiateV2
ActionProposition [resume2]: ruleLabel = connectResumeV2
ActionProposition [resume3]: ruleLabel = connectResumeV3
ActionProposition [reconnect]: ruleLabel = connectFull
ActionProposition [disconnect]: ruleLabel = close

ActionProposition [deviationPatterns]:
  label = changeMessageFieldValues

ScenarioProperty [specViolation]:
  any * ;
  deviationPatterns ;
  any * ;
  targetClientError
