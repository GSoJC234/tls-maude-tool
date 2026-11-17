TLSProfiles:
  tester:
    TestRole: Tester
    TLSRole: Server
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    CACertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_RSA_WITH_AES_256_CBC_SHA256]
    Compressions: [null]
    CertificateRequest: true
    ClientCertificateTypes: [rsa_sign]
    ClientCertificateAlgos: [rsa_pkcs1_sha256]
    SignatureAlgorithms: [rsa_pkcs1_sha256]
  target:
    TestRole: Target
    TLSRole: Client
    LibraryName: "wolfSSL"
    LibraryVersion: "5.8.2"
    LibraryPath: "/opt/wolfssl-src/examples/client/client"
    DockerImage: "tls-library-docker/benchmarks-wolfssl:latest"
    CACertificatePath: "/certs/ca-cert.pem"
    CertificatePath: "/certs/client-rsa-cert.pem"
    PrivateKeyPath: "/certs/client-rsa-key.pem"
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    CACertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_RSA_WITH_AES_256_CBC_SHA256]
    Compressions: [null]
    SignatureAlgorithms: [rsa_pkcs1_sha256]
