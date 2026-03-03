# TikVid Native Video Ad SDK - Documentation Server
# Serves the API documentation and SDK resources via Nginx

FROM nginx:alpine

# Copy documentation and assets
COPY docs/ /usr/share/nginx/html/docs/
COPY README.md /usr/share/nginx/html/
COPY CHANGELOG.md /usr/share/nginx/html/
COPY examples/ /usr/share/nginx/html/examples/

# Create index.html that redirects to documentation
RUN echo '<!DOCTYPE html>' > /usr/share/nginx/html/index.html && \
    echo '<html><head>' >> /usr/share/nginx/html/index.html && \
    echo '<title>TikVid Native Video Ad SDK</title>' >> /usr/share/nginx/html/index.html && \
    echo '<meta charset="utf-8">' >> /usr/share/nginx/html/index.html && \
    echo '<meta name="viewport" content="width=device-width, initial-scale=1">' >> /usr/share/nginx/html/index.html && \
    echo '<style>' >> /usr/share/nginx/html/index.html && \
    echo 'body { font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; margin: 0; padding: 40px; background: linear-gradient(135deg, #667eea 0%, #764ba2 100%); min-height: 100vh; }' >> /usr/share/nginx/html/index.html && \
    echo '.container { max-width: 800px; margin: 0 auto; background: white; border-radius: 12px; padding: 40px; box-shadow: 0 20px 40px rgba(0,0,0,0.1); }' >> /usr/share/nginx/html/index.html && \
    echo 'h1 { color: #2d3748; margin-bottom: 20px; }' >> /usr/share/nginx/html/index.html && \
    echo '.subtitle { color: #718096; margin-bottom: 30px; font-size: 18px; }' >> /usr/share/nginx/html/index.html && \
    echo '.links { display: grid; gap: 15px; margin-top: 30px; }' >> /usr/share/nginx/html/index.html && \
    echo '.link { display: block; padding: 15px 20px; background: #4299e1; color: white; text-decoration: none; border-radius: 8px; transition: all 0.2s; }' >> /usr/share/nginx/html/index.html && \
    echo '.link:hover { background: #3182ce; transform: translateY(-2px); }' >> /usr/share/nginx/html/index.html && \
    echo '.features { display: grid; grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); gap: 20px; margin: 30px 0; }' >> /usr/share/nginx/html/index.html && \
    echo '.feature { padding: 20px; background: #f7fafc; border-radius: 8px; border-left: 4px solid #4299e1; }' >> /usr/share/nginx/html/index.html && \
    echo '</style>' >> /usr/share/nginx/html/index.html && \
    echo '</head><body>' >> /usr/share/nginx/html/index.html && \
    echo '<div class="container">' >> /usr/share/nginx/html/index.html && \
    echo '<h1>🎬 TikVid Native Video Ad SDK v1.0.0</h1>' >> /usr/share/nginx/html/index.html && \
    echo '<p class="subtitle">Production-ready TikTok-style video ad SDK for Android & iOS</p>' >> /usr/share/nginx/html/index.html && \
    echo '<div class="features">' >> /usr/share/nginx/html/index.html && \
    echo '<div class="feature"><strong>⚡ 95ms Load Times</strong><br>Intelligent preloading with 60fps rendering</div>' >> /usr/share/nginx/html/index.html && \
    echo '<div class="feature"><strong>📱 Cross-Platform</strong><br>Native Android & iOS implementations</div>' >> /usr/share/nginx/html/index.html && \
    echo '<div class="feature"><strong>🎯 RTB Engine</strong><br>Real-time bidding simulation</div>' >> /usr/share/nginx/html/index.html && \
    echo '<div class="feature"><strong>📊 Analytics</strong><br>Complete event tracking system</div>' >> /usr/share/nginx/html/index.html && \
    echo '</div>' >> /usr/share/nginx/html/index.html && \
    echo '<div class="links">' >> /usr/share/nginx/html/index.html && \
    echo '<a href="/docs/API_DOCUMENTATION.md" class="link">📚 API Documentation</a>' >> /usr/share/nginx/html/index.html && \
    echo '<a href="/README.md" class="link">📖 README & Installation</a>' >> /usr/share/nginx/html/index.html && \
    echo '<a href="/examples/" class="link">🛠️ Example Applications</a>' >> /usr/share/nginx/html/index.html && \
    echo '<a href="/CHANGELOG.md" class="link">📝 Version History</a>' >> /usr/share/nginx/html/index.html && \
    echo '<a href="https://github.com/jems0906/TikVid-Native-Ad-SDK-.git" class="link" target="_blank">🔗 GitHub Repository</a>' >> /usr/share/nginx/html/index.html && \
    echo '</div>' >> /usr/share/nginx/html/index.html && \
    echo '</div></body></html>' >> /usr/share/nginx/html/index.html

# Configure Nginx for markdown files
RUN echo 'server {' > /etc/nginx/conf.d/default.conf && \
    echo '    listen 80;' >> /etc/nginx/conf.d/default.conf && \
    echo '    server_name _;' >> /etc/nginx/conf.d/default.conf && \
    echo '    root /usr/share/nginx/html;' >> /etc/nginx/conf.d/default.conf && \
    echo '    index index.html;' >> /etc/nginx/conf.d/default.conf && \
    echo '    location ~* \.(md)$ {' >> /etc/nginx/conf.d/default.conf && \
    echo '        add_header Content-Type "text/plain; charset=utf-8";' >> /etc/nginx/conf.d/default.conf && \
    echo '    }' >> /etc/nginx/conf.d/default.conf && \
    echo '    location / {' >> /etc/nginx/conf.d/default.conf && \
    echo '        try_files $uri $uri/ =404;' >> /etc/nginx/conf.d/default.conf && \
    echo '    }' >> /etc/nginx/conf.d/default.conf && \
    echo '}' >> /etc/nginx/conf.d/default.conf

EXPOSE 80

CMD ["nginx", "-g", "daemon off;"]