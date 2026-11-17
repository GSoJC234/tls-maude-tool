TLSProfiles:
  tester:
    TestRole: Tester
    TLSRole: Client
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/client-rsa-cert.pem"
    PrivateKeyPath: "/certs/client-rsa-key.pem"
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256]
    Compressions: [null]
    SignatureAlgorithms: [rsa_pkcs1_sha256]
    ECPointFormats: [uncompressed]
  target:
    TestRole: Target
    TLSRole: Server
    LibraryName: "openSSL"
    LibraryVersion: "1.0.1a"
    LibraryPath: "/opt/openssl/bin/openssl"
    DockerImage: "tls-library-docker/papers-tls-deepdiffer-table7-1-6-14:latest"
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/server-rsa-cert.pem"
    PrivateKeyPath: "/certs/server-rsa-key.pem"
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256]
    Compressions: [null]
    SignatureAlgorithms: [rsa_pkcs1_sha256]
    SupportedGroups: [secp256r1]
