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


ActionProposition [deviation1]: ruleLabel = deviation1
ActionProposition [sendFinished]: ruleLabel = buildServerFinishedV2
ActionProposition [sendApplicationData]: ruleLabel = buildServerApplicationDataV2

ScenarioProperty:
  anyStep* ;
  deviation1 ;
  anyStep* ;
  sendFinished ;
  anyStep* ;
  sendApplicationData
