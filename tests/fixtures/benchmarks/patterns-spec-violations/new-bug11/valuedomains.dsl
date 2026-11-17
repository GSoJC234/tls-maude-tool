ValueDomains:
  ExtensionField: [keyShares]
  TLSMsgType: [server_hello]
  KeyShareValue: [keyShare(secp256r1, server, 0)]
TypeMappings:
  getType:
    keyShares: KeyShareValue
Instances:
  addUnexpectedExtension:
    - extField: keyShares
      extValue: keyShare(secp256r1, server, 0)
      msgType: server_hello
