TLSProfiles:
  tester:
    TestRole: Tester
    TLSRole: Server
    NodeId: N1.SI
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "tlse-rsa-cert.pem"
    PrivateKeyPath: "tlse-rsa-key.pem"
    CACertificateType: ecdsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {ecdsa,sha256}
    Version: TLS13
    CipherSuites: [TLS_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedVersions: [TLS13]
    SupportedGroups: [secp256r1]
    KeyShares: [secp256r1]
    SignatureAlgorithms: [rsa_pkcs1_sha256, rsa_pss_rsae_sha256]
  target:
    TestRole: Target
    TLSRole: Client
    LibraryName: "TLSE"
    LibraryVersion: "commit-1af154"
    LibraryPath: "/opt/tlse/build/examples/tlsclienthello"
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/client-ecc-cert.pem"
    PrivateKeyPath: "/certs/client-ecc-key.pem"
    CACertificateType: ecdsa
    CertificateType: ecdsa
    PrivateKeyType: ecdsa
    CertificateSignatureAlgorithm: {ecdsa,sha256}
    Version: TLS13
    CipherSuites: [TLS_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedVersions: [TLS13]
    SupportedGroups: [secp256r1]
    KeyShares: [secp256r1]
    SignatureAlgorithms: [ecdsa_secp256r1_sha256, rsa_pkcs1_sha256]
