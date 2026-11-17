ValueDomains:
  ExtensionField: [signatureAlgorithms]
  TLSMsgType: [client_hello]
  SignatureAlgorithmsValue: [ecdsa_secp256r1_sha256]
TypeMappings:
  getType:
    signatureAlgorithms: SignatureAlgorithmsValue
Instances:
  addUnexpectedExtension:
    - extField: signatureAlgorithms
      extValue: ecdsa_secp256r1_sha256
      msgType: client_hello
