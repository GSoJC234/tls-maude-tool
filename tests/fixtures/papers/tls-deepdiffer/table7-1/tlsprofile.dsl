TLSProfiles:
  tester:
    TestRole: Tester
    applicationDataCount: 1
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
    SupportedGroups: [secp256r1]
    SignatureAlgorithms: [rsa_pkcs1_sha256]
    ClientApplicationData: byte("779af7ee9c61067ad12ab26eab53be98e08c730403dbacb5e8d2ea31c94cf0cb")
  target:
    TestRole: Target
    applicationDataCount: 1
    TLSRole: Server
    LibraryName: "openSSL"
    LibraryVersion: "1.0.1a"
    LibraryPath: "/opt/openssl/bin/openssl"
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
    SupportedGroups: [secp256r1]
    SignatureAlgorithms: [rsa_pkcs1_sha256]
