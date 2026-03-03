# Contributing to TikVid Native Video Ad SDK

Thank you for your interest in contributing to the TikVid Native Video Ad SDK! This document provides guidelines and instructions for contributing to the project.

## 🚀 Getting Started

### Prerequisites
- **Android**: Android Studio Arctic Fox+, Kotlin 1.8+, Gradle 8.0+
- **iOS**: Xcode 14+, Swift 5.7+, iOS 14.0+ deployment target
- Git for version control

### Development Setup
1. Clone the repository
2. Open Android project in Android Studio: `android/videoadssdk/`
3. Open iOS project in Xcode: `ios/VideoAdSDK/VideoAdSDK.xcodeproj`
4. Review the [README.md](README.md) for detailed setup instructions

## 📝 Code Style Guidelines

### Android (Kotlin)
- Follow [Kotlin Coding Conventions](https://kotlinlang.org/docs/coding-conventions.html)
- Use 4 spaces for indentation
- Maximum line length: 120 characters
- Use meaningful variable and function names
- Document public APIs with KDoc

### iOS (Swift)
- Follow [Swift Style Guide](https://swift.org/documentation/api-design-guidelines/)
- Use 4 spaces for indentation
- Maximum line length: 120 characters
- Use meaningful variable and function names
- Document public APIs with Swift Documentation

### Documentation
- All public APIs must have comprehensive documentation
- Include code examples in documentation
- Update README.md for significant changes
- Maintain CHANGELOG.md with all changes

## 🐛 Bug Reports

When filing a bug report, please include:
- SDK version
- Platform (Android/iOS) and OS version
- Device information
- Steps to reproduce
- Expected vs actual behavior
- Code samples (if applicable)
- Logs and error messages

## 💡 Feature Requests

For new features:
- Check existing issues to avoid duplicates
- Provide detailed description of the feature
- Explain the use case and benefits
- Consider backwards compatibility
- Include mockups or examples if applicable

## 🔧 Development Workflow

### Branch Naming
- `feature/description` - New features
- `bugfix/description` - Bug fixes
- `docs/description` - Documentation updates
- `refactor/description` - Code refactoring

### Commit Messages
Use conventional commit format:
```
type(scope): description

[optional body]

[optional footer]
```

Types:
- `feat`: New feature
- `fix`: Bug fix
- `docs`: Documentation changes
- `style`: Code style/formatting
- `refactor`: Code refactoring
- `test`: Adding tests
- `chore`: Maintenance tasks

### Pull Request Process

1. **Create Feature Branch**: Branch from `main`
2. **Develop**: Implement changes following code style guidelines
3. **Test**: Ensure all tests pass and add new tests if needed
4. **Document**: Update documentation for API changes
5. **Submit PR**: Create pull request with detailed description

#### PR Requirements
- [ ] All tests pass
- [ ] Code follows style guidelines
- [ ] Documentation updated (if applicable)
- [ ] Backwards compatibility maintained
- [ ] Performance impact considered
- [ ] Security implications reviewed

## 🧪 Testing

### Running Tests

**Android**:
```bash
cd android/videoadssdk
./gradlew test
./gradlew connectedAndroidTest
```

**iOS**:
```bash
cd ios/VideoAdSDK
xcodebuild test -scheme VideoAdSDK -destination 'platform=iOS Simulator,name=iPhone 15'
```

### Test Guidelines
- Write unit tests for all new functionality
- Maintain test coverage above 80%
- Test error conditions and edge cases
- Use meaningful test names describing behavior
- Mock external dependencies

## 📊 Performance Considerations

When contributing:
- Profile performance impact of changes
- Maintain 95ms load time targets
- Consider memory usage (target: <50MB)
- Test on low-end devices
- Monitor battery impact (<5% target)
- Benchmark frame rate performance (60fps target)

## 🔒 Security Guidelines

- Never commit API keys or sensitive data
- Validate all input parameters
- Use HTTPS for all network communications
- Follow platform security best practices
- Report security vulnerabilities privately

## 📚 Additional Resources

- [Android Development Documentation](docs/android/)
- [iOS Development Documentation](docs/ios/)
- [API Reference](docs/API_DOCUMENTATION.md)
- [Performance Optimization Guide](docs/PERFORMANCE.md)
- [Troubleshooting Guide](docs/TROUBLESHOOTING.md)

## 📞 Contact

- **Issues**: Use GitHub Issues for bug reports and feature requests
- **Discussions**: GitHub Discussions for general questions
- **Security**: security@tikvid.com for security-related issues
- **Maintainers**: @tikvid-engineering

Thank you for contributing to the TikVid Native Video Ad SDK! 🎉