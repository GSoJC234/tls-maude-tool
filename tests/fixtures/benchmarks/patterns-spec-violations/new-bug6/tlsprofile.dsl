TLSProfiles:
  tester:
    TestRole: Tester
    TLSRole: Server
    CACertificateType: ecdsa
    CertificateType: ecdsa
    PrivateKeyType: ecdsa
    CertificateSignatureAlgorithm: {ecdsa,sha256}
    CACertificateSignatureAlgorithm: {ecdsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256]
    Compressions: [null]
    CertificateRequest: true
    ClientCertificateTypes: [ecdsa_sign]
    ClientCertificateAlgos: [ecdsa_secp256r1_sha256]
    SupportedGroups: [secp256r1]
    SignatureAlgorithms: [ecdsa_secp256r1_sha256]
  target:
    TestRole: Target
    TLSRole: Client
    LibraryName: "wolfSSL"
    LibraryVersion: "5.8.2"
    LibraryPath: "/opt/wolfssl-src/examples/client/client"
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/client-ecc-cert.pem"
    PrivateKeyPath: "/certs/client-ecc-key.pem"
    CACertificateType: ecdsa
    CertificateType: ecdsa
    PrivateKeyType: ecdsa
    CertificateSignatureAlgorithm: {ecdsa,sha256}
    CACertificateSignatureAlgorithm: {ecdsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedGroups: [secp256r1]
    SignatureAlgorithms: [ecdsa_secp256r1_sha256]
