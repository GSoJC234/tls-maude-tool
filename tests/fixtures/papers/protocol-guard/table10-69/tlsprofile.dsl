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
    CipherSuites: [TLS_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedVersions: [TLS13]
    SupportedGroups: [secp521r1]
    KeyShares: [secp521r1]
    SignatureAlgorithms: [ecdsa_secp256r1_sha256]
  target:
    TestRole: Target
    TLSRole: Server
    LibraryName: "TLSE"
    LibraryVersion: "commit-1af154"
    LibraryPath: "/opt/tlse/build/examples/tlshelloworld"
    DockerImage: "tls-library-docker/papers-protocol-guard-table10-64-72:latest"
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/server-ecc-cert.pem"
    PrivateKeyPath: "/certs/server-ecc-key.pem"
    CACertificateType: ecdsa
    CertificateType: ecdsa
    PrivateKeyType: ecdsa
    CertificateSignatureAlgorithm: {ecdsa,sha256}
    Version: TLS13
    CipherSuites: [TLS_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedVersions: [TLS13]
    SupportedGroups: [secp256r1, secp384r1]
    SignatureAlgorithms: [ecdsa_secp256r1_sha256, rsa_pkcs1_sha256]
