# HttpOnly Cookies Migration Guide

## Overview
The authentication service has been migrated from storing JWT tokens in localStorage to using **HttpOnly cookies** for enhanced security.

## Security Benefits
- ✅ **XSS Protection**: JavaScript cannot access HttpOnly cookies
- ✅ **CSRF Protection**: Cookies are sent automatically by browser
- ✅ **Secure Storage**: Tokens never exposed to client-side code

## Changes Made

### 1. Modified DTOs
- **LoginResponseDTO**: Removed `accessToken`, `refreshToken`, `tokenType`, `expiresIn` fields
- **New DTOs**:
  - `LogoutResponseDTO`: Response for logout endpoint
  - `UserInfoDTO`: Response for `/me` endpoint
  - `RefreshResponseDTO`: Response for token refresh

### 2. Updated Endpoints

#### POST `/api/auth/login`
- **Request**: `{ "login": "string", "password": "string" }`
- **Response**: User metadata only (no tokens)
- **Cookies Set**:
  - `accessToken` (HttpOnly, 15 minutes, path: `/`)
  - `refreshToken` (HttpOnly, 7 days, path: `/api/auth/refresh`)

#### POST `/api/auth/refresh`
- **Request**: No body (reads `refreshToken` from cookie)
- **Response**: `{ "success": true, "message": "..." }`
- **Cookies Updated**: New `accessToken` cookie

#### POST `/api/auth/logout`
- **Request**: No body
- **Response**: `{ "success": true, "message": "..." }`
- **Cookies Cleared**: Both `accessToken` and `refreshToken`

#### GET `/api/auth/me`
- **Request**: No body (reads `accessToken` from cookie)
- **Response**: User information
- **Returns**: `{ "personId", "firstName", "lastName", "login", "role", "temporaryCredentials" }`

#### POST `/api/auth/validate`
- **Request**: No body (reads `accessToken` from cookie)
- **Response**: Token validation result

### 3. Configuration Changes

#### application.yml
```yaml
jwt:
  expiration: 900000  # 15 minutes (changed from 24 hours)
  
cookie:
  secure: false  # Set to true in production (HTTPS)
  max-age:
    access-token: 900  # 15 minutes
    refresh-token: 604800  # 7 days

cors:
  allowed-origins: http://localhost:5173  # Must be exact origin (not "*")
  allow-credentials: true  # Required for cookies
```

#### CORS Configuration
- `allowCredentials: true` - Required for cookies
- `allowedOrigins` - Must specify exact origin (cannot use "*")
- `exposedHeaders: Set-Cookie` - Allows browser to set cookies

### 4. Cookie Settings
- **HttpOnly**: `true` - JavaScript cannot access
- **Secure**: `false` (dev), `true` (production) - HTTPS only in production
- **Path**:
  - Access Token: `/` - Available for all endpoints
  - Refresh Token: `/api/auth/refresh` - Only for refresh endpoint
- **MaxAge**:
  - Access Token: 900 seconds (15 minutes)
  - Refresh Token: 604800 seconds (7 days)

## Frontend Migration Required

### Before (localStorage)
```javascript
// Login
const response = await axios.post('/api/auth/login', credentials);
localStorage.setItem('accessToken', response.data.accessToken);
localStorage.setItem('refreshToken', response.data.refreshToken);

// API calls
axios.get('/api/resource', {
  headers: { Authorization: `Bearer ${localStorage.getItem('accessToken')}` }
});
```

### After (HttpOnly cookies)
```javascript
// Login - cookies set automatically
const response = await axios.post('/api/auth/login', credentials, {
  withCredentials: true
});
// No need to store tokens!

// API calls - cookies sent automatically
axios.get('/api/resource', {
  withCredentials: true  // Browser sends cookies automatically
});

// Logout
axios.post('/api/auth/logout', {}, {
  withCredentials: true
});

// Get current user
axios.get('/api/auth/me', {
  withCredentials: true
});
```

### Important Frontend Changes
1. **Add `withCredentials: true`** to all axios requests
2. **Remove all localStorage token operations**
3. **Remove Authorization header** - cookies sent automatically
4. **Update axios defaults**:
```javascript
axios.defaults.withCredentials = true;
```

## Production Deployment

### Required Changes for Production
1. Set `cookie.secure: true` in `application.yml`
2. Use HTTPS for all connections
3. Update `cors.allowed-origins` to production URL
4. Consider adding `SameSite` attribute (Spring Boot 3+):
```java
accessCookie.setAttribute("SameSite", "Strict");
```

## Testing

### Test Login
```bash
curl -X POST http://localhost:8082/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"login":"admin","password":"password"}' \
  -c cookies.txt -v
```

### Test with Cookies
```bash
curl -X GET http://localhost:8082/api/auth/me \
  -b cookies.txt -v
```

### Test Logout
```bash
curl -X POST http://localhost:8082/api/auth/logout \
  -b cookies.txt -c cookies.txt -v
```

## Troubleshooting

### Cookies Not Being Set
- Check CORS configuration (`allowCredentials: true`)
- Verify `withCredentials: true` in frontend requests
- Check browser console for CORS errors

### Cookies Not Being Sent
- Ensure `withCredentials: true` in all requests
- Check cookie path matches request path
- Verify cookie hasn't expired

### CORS Errors
- Cannot use `allowedOrigins: "*"` with `allowCredentials: true`
- Must specify exact origin (e.g., `http://localhost:5173`)
- Check browser console for specific CORS error

## Security Notes
- ✅ HttpOnly cookies prevent XSS attacks
- ✅ Short-lived access tokens (15 minutes)
- ✅ Refresh tokens only accessible to refresh endpoint
- ⚠️ Set `secure: true` in production (HTTPS only)
- ⚠️ Consider implementing CSRF protection for production
- ⚠️ Use `SameSite` cookie attribute in production
