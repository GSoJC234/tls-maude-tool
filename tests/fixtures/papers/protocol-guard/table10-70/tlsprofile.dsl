TLSProfiles:
  tester:
    TestRole: Tester
    TLSRole: Client
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/client-ecc-cert.pem"
    PrivateKeyPath: "/certs/client-ecc-key.pem"
    CACertificateType: ecdsa
    CertificateType: ecdsa
    PrivateKeyType: ecdsa
    CertificateSignatureAlgorithm: {ecdsa,sha256}
    Version: TLS13
    CipherSuites: [TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedVersions: [TLS13, TLS12]
    SupportedGroups: [secp256r1, secp384r1]
    KeyShares: [secp256r1]
    SignatureAlgorithms: [ecdsa_secp256r1_sha256, rsa_pkcs1_sha256]
    PSKKeyExchangeModes: [psk_dhe_ke]
  target:
    TestRole: Target
    TLSRole: Server
    LibraryName: "TLSE"
    LibraryVersion: "commit-1af154"
    LibraryPath: "/opt/tlse/build/examples/tlshelloworld"
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/server-ecc-cert.pem"
    PrivateKeyPath: "/certs/server-ecc-key.pem"
    CACertificateType: ecdsa
    CertificateType: ecdsa
    PrivateKeyType: ecdsa
    CertificateSignatureAlgorithm: {ecdsa,sha256}
    Version: TLS13
    CipherSuites: [TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256, TLS_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedVersions: [TLS13, TLS12]
    SupportedGroups: [secp256r1, secp384r1]
    SignatureAlgorithms: [ecdsa_secp256r1_sha256, rsa_pkcs1_sha256]
