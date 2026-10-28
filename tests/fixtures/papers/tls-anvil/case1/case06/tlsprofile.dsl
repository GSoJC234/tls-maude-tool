// Per-finding endpoint profile for TLS-Anvil Table 2 case06; this directory is an independent run unit.
TLSProfiles:
  tester:
    TestRole: Tester
    NodeId: N1.SI
    TLSRole: Server
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/server-ecc-cert.pem"
    PrivateKeyPath: "/certs/server-ecc-key.pem"
    CACertificateType: ecdsa
    CertificateType: ecdsa
    PrivateKeyType: ecdsa
    CertificateSignatureAlgorithm: {ecdsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedGroups: [secp192r1]
    SignatureAlgorithms: [ecdsa_secp256r1_sha256]
  target:
    TestRole: Target
    TLSRole: Client
    LibraryName: "MatrixSSL"
    LibraryVersion: "4.3.0"
    LibraryPath: "/opt/matrixssl/bin/tls-anvil-case06"
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/client-rsa-cert.pem"
    PrivateKeyPath: "/certs/client-rsa-key.pem"
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedGroups: [secp256r1, secp384r1]
    SignatureAlgorithms: [ecdsa_secp256r1_sha256]
