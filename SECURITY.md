# Security Policy

## Supported Versions

The following versions of TikVid Native Video Ad SDK are currently supported with security updates:

| Version | Supported          |
| ------- | ------------------ |
| 1.0.x   | ✅ Current Release |

## Reporting a Vulnerability

We take security vulnerabilities seriously. If you discover a security vulnerability in the TikVid Native Video Ad SDK, please report it responsibly.

### How to Report

1. **DO NOT** create a public GitHub issue for security vulnerabilities
2. **DO** send a detailed report to: security@tikvid.com
3. **DO** include the following information:
   - Description of the vulnerability
   - Steps to reproduce
   - Potential impact assessment
   - Suggested fix (if available)
   - Your contact information

### What to Expect

- **Acknowledgment**: We will acknowledge receipt within 24 hours
- **Initial Assessment**: Initial assessment within 72 hours
- **Regular Updates**: Progress updates every 7 days until resolution
- **Resolution Timeline**: Critical vulnerabilities addressed within 30 days
- **Credit**: Public acknowledgment (unless you prefer to remain anonymous)

### Vulnerability Types We're Particularly Concerned About

- **Data Exposure**: Unauthorized access to user data or analytics
- **Code Injection**: Malicious code execution through ad content
- **Authentication Bypass**: Unauthorized SDK or API access
- **Privacy Violations**: Unintended data collection or transmission
- **Denial of Service**: Resource exhaustion or app crashes
- **Network Security**: Man-in-the-middle or insecure communications

### Security Best Practices for Integration

When integrating the TikVid SDK into your app:

1. **API Key Management**: Store API keys securely, never in source code
2. **Network Security**: Ensure HTTPS-only communications
3. **Input Validation**: Validate all configuration parameters
4. **Permissions**: Request only necessary permissions
5. **Updates**: Keep the SDK updated to the latest version
6. **Testing**: Test in secure environments before production

### Security Features Built-In

The TikVid SDK includes several security measures:

- **HTTPS Enforcement**: All network communications use HTTPS
- **Input Sanitization**: All external inputs are validated and sanitized
- **Secure Storage**: Cached content is stored securely
- **Certificate Pinning**: Protection against man-in-the-middle attacks
- **Data Minimization**: Only necessary data is collected and transmitted
- **Encryption**: Sensitive data is encrypted at rest and in transit

### Contact Information

- **Security Team**: security@tikvid.com
- **General Issues**: Use GitHub Issues for non-security bugs
- **GPG Key**: Available upon request for encrypted communications

Thank you for helping keep TikVid and our users safe!