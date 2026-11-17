ValueDomains:
  ExtensionField: [keyShares]
  TLSMsgType: [client_hello]
  KeyShareValue: [keyShare(secp256r1, client, 6804)]
TypeMappings:
  getType:
    keyShares: KeyShareValue
Instances:
  addUnexpectedExtension:
    - extField: keyShares
      extValue: keyShare(secp256r1, client, 6804)
      msgType: client_hello
