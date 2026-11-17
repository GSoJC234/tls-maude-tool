TLSProfiles:
  tester:
    TestRole: Tester
    TLSRole: Server
    CACertificateType: ecdsa
    CertificateType: ecdsa
    PrivateKeyType: ecdsa
    CertificateSignatureAlgorithm: {ecdsa,sha256}
    CACertificateSignatureAlgorithm: {ecdsa,sha256}
    Version: TLS13
    CipherSuites: [TLS_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedVersions: [TLS13]
    SignatureAlgorithms: [ecdsa_secp256r1_sha256]
    SupportedGroups: [secp256r1]
    KeyShares: [secp256r1]
  target:
    TestRole: Target
    TLSRole: Client
    LibraryName: "mbedTLS"
    LibraryVersion: "4.0.0"
    LibraryPath: "/opt/mbedtls/build/programs/ssl/ssl_client2"
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/client-ecc-cert.pem"
    PrivateKeyPath: "/certs/client-ecc-key.pem"
    CACertificateType: ecdsa
    CertificateType: ecdsa
    PrivateKeyType: ecdsa
    CertificateSignatureAlgorithm: {ecdsa,sha256}
    CACertificateSignatureAlgorithm: {ecdsa,sha256}
    Version: TLS13
    CipherSuites: [TLS_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedVersions: [TLS13]
    SignatureAlgorithms: [ecdsa_secp256r1_sha256]
    SupportedGroups: [secp256r1]
    KeyShares: [secp256r1]
