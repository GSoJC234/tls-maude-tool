// Per-finding endpoint profile for TLS-Anvil Table 2 case03; this directory is an independent run unit.
TLSProfiles:
  tester:
    TestRole: Tester
    NodeId: N1.SI
    TLSRole: Server
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/server-rsa-cert.pem"
    PrivateKeyPath: "/certs/server-rsa-key.pem"
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS13
    CipherSuites: [TLS_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedVersions: [TLS13]
    SupportedGroups: [secp256r1]
    KeyShares: [secp256r1]
    SignatureAlgorithms: [rsa_pss_rsae_sha256]
  target:
    TestRole: Target
    TLSRole: Client
    LibraryName: "wolfSSL"
    LibraryVersion: "4.5.0"
    LibraryPath: "/opt/wolfssl-src/examples/client/client"
    DockerImage: "tls-library-docker/papers-tls-anvil-case2:latest"
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/client-rsa-cert.pem"
    PrivateKeyPath: "/certs/client-rsa-key.pem"
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS13
    CipherSuites: [TLS_AES_128_GCM_SHA256]
    Compressions: [null]
    SupportedVersions: [TLS13]
    SupportedGroups: [secp256r1]
    KeyShares: [secp256r1]
    SignatureAlgorithms: [rsa_pss_rsae_sha256]
