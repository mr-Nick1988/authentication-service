# Authentication Service API Endpoints

## Base URL
```
http://localhost:8082/api/auth
```

## Endpoints

### 1. Register User
**POST** `/register`

**Request:**
```json
{
  "personId": "12345678",
  "firstName": "John",
  "lastName": "Doe",
  "login": "johndoe",
  "password": "SecurePass123!",
  "role": "PATIENT"
}
```

**Response:** `201 Created`
```json
{
  "id": 1,
  "personId": "12345678",
  "firstName": "John",
  "lastName": "Doe",
  "login": "johndoe",
  "role": "PATIENT",
  "temporaryCredentials": true,
  "active": true
}
```

---

### 2. Login (Sets HttpOnly Cookies)
**POST** `/login`

**Request:**
```json
{
  "login": "johndoe",
  "password": "SecurePass123!"
}
```

**Response:** `200 OK`
```json
{
  "personId": "12345678",
  "firstName": "John",
  "lastName": "Doe",
  "role": "PATIENT",
  "temporaryCredentials": true
}
```

**Cookies Set:**
- `accessToken` (HttpOnly, 15 min, path: `/`)
- `refreshToken` (HttpOnly, 7 days, path: `/api/auth/refresh`)

---

### 3. Get Current User
**GET** `/me`

**Requires:** `accessToken` cookie

**Response:** `200 OK`
```json
{
  "personId": "12345678",
  "firstName": "John",
  "lastName": "Doe",
  "login": "johndoe",
  "role": "PATIENT",
  "temporaryCredentials": false
}
```

**Error:** `401 Unauthorized` if no valid token

---

### 4. Refresh Token
**POST** `/refresh`

**Requires:** `refreshToken` cookie

**Response:** `200 OK`
```json
{
  "success": true,
  "message": "Token refreshed successfully"
}
```

**Cookies Updated:**
- New `accessToken` cookie set

**Error:** `401 Unauthorized` if no valid refresh token

---

### 5. Validate Token
**POST** `/validate`

**Requires:** `accessToken` cookie

**Response:** `200 OK`
```json
{
  "valid": true,
  "personId": "12345678",
  "role": "PATIENT",
  "message": "Token is valid"
}
```

**Error Response:**
```json
{
  "valid": false,
  "message": "No access token found in cookies"
}
```

---

### 6. Logout (Clears Cookies)
**POST** `/logout`

**Response:** `200 OK`
```json
{
  "success": true,
  "message": "Logged out successfully"
}
```

**Cookies Cleared:**
- `accessToken` deleted
- `refreshToken` deleted

---

### 7. Change Password
**POST** `/change-password`

**Request:**
```json
{
  "currentLogin": "johndoe",
  "oldPassword": "OldPass123!",
  "newLogin": "johndoe",
  "newPassword": "NewPass123!"
}
```

**Response:** `200 OK`
```
"Password changed successfully"
```

---

## Frontend Integration Examples

### Axios Configuration
```javascript
import axios from 'axios';

const api = axios.create({
  baseURL: 'http://localhost:8082/api/auth',
  withCredentials: true  // CRITICAL: Enables cookies
});

export default api;
```

### Login Example
```javascript
const login = async (credentials) => {
  try {
    const response = await api.post('/login', credentials);
    // Cookies are set automatically by browser
    console.log('User:', response.data);
    return response.data;
  } catch (error) {
    console.error('Login failed:', error.response?.data);
    throw error;
  }
};
```

### Get Current User
```javascript
const getCurrentUser = async () => {
  try {
    const response = await api.get('/me');
    return response.data;
  } catch (error) {
    if (error.response?.status === 401) {
      // Token expired or invalid - redirect to login
      window.location.href = '/login';
    }
    throw error;
  }
};
```

### Logout Example
```javascript
const logout = async () => {
  try {
    await api.post('/logout');
    // Cookies cleared automatically
    window.location.href = '/login';
  } catch (error) {
    console.error('Logout failed:', error);
  }
};
```

### Automatic Token Refresh
```javascript
// Add response interceptor for automatic token refresh
api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const originalRequest = error.config;
    
    // If 401 and not already retried
    if (error.response?.status === 401 && !originalRequest._retry) {
      originalRequest._retry = true;
      
      try {
        // Try to refresh token
        await api.post('/refresh');
        // Retry original request
        return api(originalRequest);
      } catch (refreshError) {
        // Refresh failed - redirect to login
        window.location.href = '/login';
        return Promise.reject(refreshError);
      }
    }
    
    return Promise.reject(error);
  }
);
```

---

## Testing with cURL

### Login
```bash
curl -X POST http://localhost:8082/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"login":"johndoe","password":"SecurePass123!"}' \
  -c cookies.txt \
  -v
```

### Get Current User
```bash
curl -X GET http://localhost:8082/api/auth/me \
  -b cookies.txt \
  -v
```

### Refresh Token
```bash
curl -X POST http://localhost:8082/api/auth/refresh \
  -b cookies.txt \
  -c cookies.txt \
  -v
```

### Logout
```bash
curl -X POST http://localhost:8082/api/auth/logout \
  -b cookies.txt \
  -c cookies.txt \
  -v
```

---

## Security Notes

### Development (localhost)
- `cookie.secure: false` - Works over HTTP
- CORS origin: `http://localhost:5173`

### Production
- ✅ Set `cookie.secure: true` - HTTPS only
- ✅ Update CORS origin to production URL
- ✅ Use strong JWT secret (256+ bits)
- ✅ Consider adding CSRF protection
- ✅ Add rate limiting for login attempts
- ✅ Implement refresh token rotation
- ✅ Add `SameSite` cookie attribute

### Cookie Security Features
- **HttpOnly**: JavaScript cannot access (XSS protection)
- **Secure**: HTTPS only in production
- **Path**: Refresh token only for `/api/auth/refresh`
- **MaxAge**: Short-lived access tokens (15 min)
