# Spring Kafka SSL

Spring Boot integration with Apache Kafka using **SSL/TLS and Mutual TLS (mTLS)**.

## Kafka SSL / TLS Architecture

```text
                         KAFKA SSL / TLS
                         ────────────────

                    ┌─────────────────┐
                    │     Kafka CA    │
                    │                 │
                    │    ca.key       │
                    │    ca.crt       │
                    └────────┬────────┘
                             │
                      signs certificates
                             │
                ┌────────────┴────────────┐
                │                         │
                ▼                         ▼
      ┌──────────────────┐      ┌──────────────────┐
      │   Kafka Server   │      │  Spring Boot     │
      │                  │      │     Client       │
      │  server.key      │      │                  │
      │  server.crt      │      │  client.key      │
      │                  │      │  client.crt      │
      └────────┬─────────┘      └────────┬─────────┘
               │                         │
               ▼                         ▼
      server.keystore.p12       client.keystore.p12

               │                         │
               │                         │
               ▼                         ▼
      server.truststore.p12      client.truststore.p12

          Kafka verifies             Spring Boot verifies
             client                     Kafka
```

---

# 1. `ca.key`

```text
ca.key
  │
  └── CA PRIVATE KEY
```

## Purpose

`ca.key` is the **private key of the Certificate Authority (CA)**.

The CA acts as a trusted authority that signs certificates.

It is used to sign:

* `server.crt`
* `client.crt`

For example:

```bash
openssl x509 \
    -req \
    -in client.csr \
    -CA ca.crt \
    -CAkey ca.key \
    -out client.crt
```

The relationship is:

```text
ca.key
   │
   └── signs
          │
          ▼
      client.crt
```

### ⚠️ Important

`ca.key` is **SECRET**.

Never commit it to GitHub.

Do not give it to:

* Kafka
* Spring Boot
* GitHub
* Other developers

It should normally remain only in the environment where certificates are created.

---

# 2. `ca.crt`

```text
ca.crt
  │
  └── CA PUBLIC CERTIFICATE
```

`ca.crt` is the **public certificate of the Certificate Authority**.

Unlike `ca.key`, this certificate can be distributed to systems that need to trust certificates signed by your CA.

For example:

```text
Spring Boot
     │
     │ trusts
     ▼
  ca.crt
```

Spring Boot uses `ca.crt` to determine:

> "I trust certificates that were signed by this CA."

---

# 3. `server.key`

```text
server.key
    │
    └── Kafka PRIVATE KEY
```

`server.key` belongs to the Kafka server.

Kafka uses this private key during TLS communication.

Conceptually:

```text
Kafka
 │
 ├── server.key
 │
 └── server.crt
```

The private key must remain **secret**.

---

# 4. `server.crt`

```text
server.crt
    │
    └── Kafka SERVER CERTIFICATE
```

`server.crt` identifies the Kafka server to clients.

When Spring Boot connects to Kafka:

```text
Spring Boot
     │
     │ "Who are you?"
     ▼
   Kafka
     │
     │ "Here is my certificate"
     ▼
server.crt
```

Spring Boot verifies:

```text
server.crt
     │
     ▼
Was it signed by a trusted CA?
     │
     ▼
client.truststore.p12
     │
     ▼
    ca.crt
```

If the certificate is trusted:

```text
Kafka trusted ✓
```

---

# 5. `server.keystore.p12`

`server.keystore.p12` contains Kafka's **identity**.

Conceptually:

```text
server.key
     +
server.crt
     │
     ▼
server.keystore.p12
     │
     ▼
    Kafka
```

The keystore contains:

* Kafka's private key
* Kafka's certificate
* Certificate chain, if configured

Kafka can then use the PKCS12 keystore instead of directly loading the individual `.key` and `.crt` files.

Example Kafka configuration:

```properties
ssl.keystore.type=PKCS12
ssl.keystore.location=/home/vikas/kafka-ssl/server.keystore.p12
ssl.keystore.password=changeit
```

### Key concept

```text
Keystore = "WHO AM I?"
```

---

# 6. `server.truststore.p12`

The server truststore tells Kafka:

> "Which certificates should I trust?"

For mTLS, Kafka needs to trust the CA that signed the client's certificate.

Therefore:

```text
server.truststore.p12
        │
        └── ca.crt
```

The verification flow is:

```text
Spring Boot
     │
     │ client.crt
     ▼
   Kafka
     │
     │ "Was client.crt signed
     │  by a trusted CA?"
     ▼
server.truststore.p12
     │
     └── ca.crt
```

If the certificate was signed by the trusted CA:

```text
Client trusted ✓
```

### Key concept

```text
Truststore = "WHO DO I TRUST?"
```

---

# 7. `client.key`

```text
client.key
    │
    └── Spring Boot PRIVATE KEY
```

`client.key` is the private key of the Spring Boot client.

It is required when Kafka is configured for mutual TLS:

```properties
ssl.client.auth=required
```

The client uses the private key to prove that it owns the identity represented by `client.crt`.

Keep this file **secret**.

---

# 8. `client.crt`

```text
client.crt
     │
     └── Spring Boot CLIENT CERTIFICATE
```

`client.crt` identifies the Spring Boot application to Kafka.

During mTLS:

```text
Kafka
  │
  │ "Give me your certificate"
  ▼
Spring Boot
  │
  └── client.crt
```

Kafka then verifies:

```text
client.crt
     │
     ▼
signed by?
     │
     ▼
ca.crt
     │
     ▼
trusted ✓
```

---

# 9. `client.keystore.p12`

The client keystore packages the Spring Boot client's identity into a Java-compatible PKCS12 keystore.

Conceptually:

```text
client.key
     +
client.crt
     │
     ▼
client.keystore.p12
     │
     ▼
Spring Boot
```

It may also contain the certificate chain.

Spring Boot configuration:

```properties
spring.kafka.ssl.key-store-location=classpath:client.keystore.p12
spring.kafka.ssl.key-store-password=changeit
spring.kafka.ssl.key-store-type=PKCS12
spring.kafka.ssl.key-password=changeit
```

### Key concept

```text
client.keystore.p12
        │
        ├── client private key
        │
        └── client certificate
```

---

# 10. `client.truststore.p12`

The client truststore tells Spring Boot:

> "I trust this CA."

Conceptually:

```text
client.truststore.p12
        │
        └── ca.crt
```

Spring Boot uses it to validate Kafka's certificate:

```text
Kafka
  │
  └── server.crt
          │
          ▼
     Spring Boot
          │
          ▼
client.truststore.p12
          │
          └── ca.crt
```

If `server.crt` was signed by the trusted CA:

```text
Kafka trusted ✓
```

Spring Boot configuration:

```properties
spring.kafka.ssl.trust-store-location=classpath:client.truststore.p12
spring.kafka.ssl.trust-store-password=changeit
spring.kafka.ssl.trust-store-type=PKCS12
```

---

# Complete Kafka SSL Folder

Your SSL directory can look like this:

```text
/home/vikas/kafka-ssl/
│
├── ca.key
├── ca.crt
│
├── server.key
├── server.crt
├── server.keystore.p12
├── server.truststore.p12
│
├── client.key
├── client.crt
├── client.keystore.p12
└── client.truststore.p12
```

### Do NOT commit these private files

```text
❌ ca.key
❌ server.key
❌ client.key
```

A `.gitignore` can be used:

```gitignore
# Private keys
*.key

# Keystores / truststores
*.p12
*.jks
```

You should also avoid committing passwords used for these files.

---

# Keystore vs Truststore

This is the most important concept to remember.

```text
                 ┌─────────────────┐
                 │    KEYSTORE     │
                 └────────┬────────┘
                          │
                    "WHO AM I?"
                          │
                 ┌────────┴────────┐
                 │                 │
             Private Key      Own Certificate
```

Whereas:

```text
                 ┌─────────────────┐
                 │   TRUSTSTORE    │
                 └────────┬────────┘
                          │
                  "WHO DO I TRUST?"
                          │
                    CA Certificate
```

Therefore:

| Store      | Purpose     | Contains                      |
| ---------- | ----------- | ----------------------------- |
| Keystore   | My identity | Private key + own certificate |
| Truststore | Who I trust | Trusted CA certificates       |

---

# Complete mTLS Flow

The complete TLS/mTLS communication can be understood in these steps.

## 1. Spring Boot connects to Kafka

```text
Spring Boot
     │
     │ TLS connection
     ▼
   Kafka
```

---

## 2. Kafka sends its certificate

```text
Kafka
  │
  │ server.crt
  ▼
Spring Boot
```

---

## 3. Spring Boot verifies Kafka

Spring Boot checks:

```text
server.crt
    │
    ▼
client.truststore.p12
    │
    ▼
  ca.crt
    │
    ▼
Trusted ✓
```

If verification succeeds:

```text
Kafka identity verified ✓
```

---

## 4. Kafka requests a client certificate

Because Kafka is configured with:

```properties
ssl.client.auth=required
```

Kafka asks Spring Boot for a client certificate:

```text
Kafka
  │
  │ "Give me your certificate"
  ▼
Spring Boot
```

---

## 5. Spring Boot sends its certificate

Spring Boot provides:

```text
client.crt
```

```text
Spring Boot
     │
     │ client.crt
     ▼
   Kafka
```

The private key:

```text
client.key
```

never gets sent to Kafka.

It is used locally by the client to prove ownership of the certificate.

---

## 6. Kafka verifies the client certificate

Kafka checks:

```text
client.crt
     │
     ▼
server.truststore.p12
     │
     ▼
   ca.crt
     │
     ▼
Trusted ✓
```

If verification succeeds:

```text
Spring Boot identity verified ✓
```

---

## 7. TLS handshake completes

```text
             TLS / mTLS
        ───────────────────

Spring Boot                    Kafka
     │                           │
     │──── server verification ─►│
     │                           │
     │◄──── server.crt ──────────│
     │                           │
     │──── client.crt ──────────►│
     │                           │
     │──── certificate proof ───►│
     │                           │
     │◄──── TLS handshake ───────│
     │                           │
     │       Handshake ✓         │
```

---

# 8. Kafka Data Is Encrypted

After the TLS handshake:

```text
Spring Boot
     │
     │══════════════════════════╗
     │     ENCRYPTED DATA       ║
     │══════════════════════════╝
     ▼
   Kafka
```

Both authentication and encryption are provided by TLS.

---

# Why `certificate_required` Happens

If you see:

```text
org.apache.kafka.common.errors.SslAuthenticationException:
Failed to process post-handshake messages

Caused by:
javax.net.ssl.SSLHandshakeException:
(certificate_required) Received fatal alert: certificate_required
```

this usually means Kafka is configured to require a client certificate:

```properties
ssl.client.auth=required
```

The flow reaches:

```text
Kafka
  │
  │ "Give me your client certificate"
  ▼
Spring Boot
```

But Spring Boot does not have a usable client identity configured.

For example, if you configure only:

```properties
spring.kafka.ssl.trust-store-location=classpath:client.truststore.p12
spring.kafka.ssl.trust-store-password=changeit
spring.kafka.ssl.trust-store-type=PKCS12
```

you have configured:

```text
WHO DO I TRUST?
       │
       ▼
Truststore
```

but not:

```text
WHO AM I?
    │
    ▼
Keystore
```

Therefore Kafka requests:

```text
client.crt
```

but the Spring Boot client cannot provide its certificate/private-key identity.

---

# Required Spring Boot Configuration for mTLS

When Kafka requires client authentication, configure both:

### Truststore

Used to verify Kafka:

```properties
spring.kafka.ssl.trust-store-location=classpath:client.truststore.p12
spring.kafka.ssl.trust-store-password=changeit
spring.kafka.ssl.trust-store-type=PKCS12
```

### Keystore

Used to identify Spring Boot:

```properties
spring.kafka.ssl.key-store-location=classpath:client.keystore.p12
spring.kafka.ssl.key-store-password=changeit
spring.kafka.ssl.key-store-type=PKCS12
spring.kafka.ssl.key-password=changeit
```

Conceptually:

```text
                 Spring Boot
                     │
          ┌──────────┴──────────┐
          │                     │
          ▼                     ▼
      KEYSTORE              TRUSTSTORE
          │                     │
     "Who am I?"          "Who do I trust?"
          │                     │
          ▼                     ▼
 client.key +             ca.crt
 client.crt                   │
          │                    │
          │                    │
          ▼                    ▼
      Kafka identity       Kafka identity
                           verification
```

---

# Final Mental Model

For Kafka SSL/mTLS, remember:

```text
                CERTIFICATE AUTHORITY
                       │
              ┌────────┴────────┐
              │                 │
              ▼                 ▼
        Kafka certificate   Client certificate
              │                 │
              ▼                 ▼
         server.crt          client.crt
              │                 │
              │                 │
              ▼                 ▼
       Kafka's identity    Client's identity
```

And:

```text
KEYSTORE
────────

"My identity"

Private key
    +
Own certificate
```

```text
TRUSTSTORE
──────────

"Who I trust"

CA certificate(s)
```

For Spring Boot:

```text
client.keystore.p12
        │
        ├── client private key
        └── client certificate

client.truststore.p12
        │
        └── CA certificate
```

For Kafka:

```text
server.keystore.p12
        │
        ├── server private key
        └── server certificate

server.truststore.p12
        │
        └── CA certificate
```

### One-line interview answer

> **A keystore contains my identity (private key + certificate), while a truststore contains the CA certificates I trust. In Kafka mTLS, the client uses its keystore to prove its identity and its truststore to verify Kafka; Kafka does the reverse using its own keystore and truststore.**

---

## Project Structure

A typical Spring Boot project can be organized as:

```text
spring-kafka-ssl/
│
├── src/
│   └── main/
│       ├── java/
│       │   └── ...
│       │
│       └── resources/
│           ├── application.properties
│           ├── client.keystore.p12
│           └── client.truststore.p12
│
├── pom.xml
├── .gitignore
└── README.md
```

> **Security note:** For a real production project, avoid committing private keys, keystores, passwords, or CA private keys to GitHub. Use a secrets manager, mounted secrets, environment variables, or another secure certificate-management mechanism.
