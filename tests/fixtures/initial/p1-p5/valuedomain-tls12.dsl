ValueDomains:
  ExtensionField: [pskKeyExchangeMode, supportedGroups]
  PskKeyExchangeModeValue: [psk_dhe_ke]
  MessageField: [certificateList]
  CertificateListValue: [empty_certificate_list]
  TLSMsgType: [server_hello, client_hello, certificate]
  InjectMessageType: [tls-12-finished]
TypeMappings:
  getType:
    pskKeyExchangeMode: PskKeyExchangeModeValue
    certificateList: CertificateListValue
Instances:
  addUnexpectedExtension:
    - extField: pskKeyExchangeMode
      extValue: psk_dhe_ke
      msgType: server_hello
  removeNecessaryExtension:
    - extField: supportedGroups
      msgType: client_hello
  changeMessageFieldValues:
    - msgField: certificateList
      msgValue: empty_certificate_list
      msgType: certificate
  skipExpectedMessage:
    - msgType: certificate
  injectMessage:
    - msgType: tls-12-finished
