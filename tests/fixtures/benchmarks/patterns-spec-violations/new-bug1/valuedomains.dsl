ValueDomains:
  ExtensionField: [pskKeyExchangeMode]
  TLSMsgType: [server_hello]
  PskKeyExchangeModeValue: [psk_dhe_ke]
TypeMappings:
  getType:
    pskKeyExchangeMode: PskKeyExchangeModeValue
Instances:
  addUnexpectedExtension:
    - extField: pskKeyExchangeMode
      extValue: psk_dhe_ke
      msgType: server_hello
