StateProposition [handshakeDone]: server.state = done and client.state = done
StateProposition [targetServerError]: server.state = error
StateProposition [targetClientError]: client.state = error

ActionProposition [renegotiate]: ruleLabel = renegotiateV2
ActionProposition [resume2]: ruleLabel = connectResumeV2
ActionProposition [resume3]: ruleLabel = connectResumeV3
ActionProposition [reconnect]: ruleLabel = connectFull
ActionProposition [disconnect]: ruleLabel = close
ActionProposition [targetClientAlertProcessed]: ruleLabel = processClientAlertAndClose
ActionProposition [targetServerAlertProcessed]: ruleLabel = processServerAlertAndClose


ActionProposition [deviation1]: ruleLabel = buildEarlyDataV3 and node = client

ScenarioProperty:
  anyStep* ;
  handshakeDone ;
  disconnect ;
  resume3 ;
  anyStep* ;
  deviation1 ;
  anyStep* ;
  targetServerError ;
  targetServerAlertProcessed
