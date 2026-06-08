# Employee Management System - JWT Authentication Module

## Tổng Quan Dự Án

Hệ thống Quản lý Nhân sự (Employee Management System) với module bảo mật JWT sử dụng cơ chế Stateless Authentication. Hệ thống đảm bảo an toàn API bằng cách kết hợp Access Token và Refresh Token với cơ chế thu hồi token trong cơ sở dữ liệu.

## Kiến Trúc & Công Nghệ

- **Framework**: Spring Boot 4.0.6
- **Security**: Spring Security + JWT (JJWT)
- **Database**: MySQL
- **ORM**: Spring Data JPA + Hibernate
- **Java Version**: 21
- **Dependencies**: 
  - spring-boot-starter-data-jpa
  - spring-boot-starter-security
  - spring-boot-starter-web
  - jjwt-api, jjwt-impl, jjwt-jackson (0.11.5)

## Phân Tích: Access Token vs Refresh Token

### 1. Access Token

**Mục đích**: 
- Cấp quyền truy cập tức thời vào các API của hệ thống
- Chứa thông tin người dùng (username) và danh sách quyền (roles) được trích xuất bằng Stream API
- Được kiểm tra trên mỗi request (stateless validation)

**Vòng đời**:
- Thời gian sống: 15 phút (ngắn)
- Được sinh ra khi đăng nhập hoặc khi refresh token được sử dụng
- Tự động hết hạn sau 15 phút

**Phương án lưu trữ**:
```
Client Side:
- Lưu trữ trong memory (tốt nhất - không persistent)
- Hoặc sessionStorage (an toàn hơn localStorage)
- TUYỆT ĐỐI không lưu trong localStorage (dễ bị XSS)

Server Side:
- Lưu trữ thông tin token vào bảng Token (revoked=false, expired=false)
- Dùng cho việc kiểm kê và audit log
```

**Cách kiểm tra hợp lệ**:
1. Kiểm tra chữ ký (signature) để đảm bảo không bị giả mạo
2. Kiểm tra ngày hết hạn trên JWT claim
3. Kiểm tra trong database có revoked=true hay không (quan trọng nhất!)

### 2. Refresh Token

**Mục đích**:
- Giúp người dùng lấy Access Token mới mà không cần đăng nhập lại
- Duy trì phiên làm việc liên tục
- Chỉ dùng một lần tại endpoint `/api/auth/refresh`

**Vòng đời**:
- Thời gian sống: 7 ngày (dài)
- Được sinh ra khi đăng nhập
- Có thể được refresh lại khi gần hết hạn

**Phương án lưu trữ**:
```
Client Side:
- Lưu trữ trong cookie HttpOnly + Secure + SameSite
- Hoặc sessionStorage nếu là short-lived session
- KHÔNG sử dụng localStorage

Server Side:
- Lưu trữ trong bảng Token (revoked=false, expired=false)
- Bắt buộc kiểm tra database khi refresh
```

**Cách kiểm tra hợp lệ**:
1. Tìm token trong database
2. Kiểm tra revoked=false AND expired=false
3. Kiểm tra chữ ký và thời gian hết hạn trên JWT
4. Chỉ trả lại Access Token mới (Refresh Token giữ nguyên hoặc có thể rotate)

### 3. Bảng So Sánh

```
Tiêu chí              | Access Token      | Refresh Token
--------------------|-------------------|------------------
Thời gian sống       | 15 phút           | 7 ngày
Tần suất sử dụng     | Mỗi request       | Khi token hết hạn
Chứa thông tin       | Username, Roles   | Không (minimal)
Lưu DB              | Có (để revoke)    | Có (để revoke)
Scope               | Truy cập API      | Làm mới token
Độ tổn hại khi lộ   | Trung bình        | Cao (7 ngày)
```

## Rủi Ro Khi Bị Lộ Token & Giải Pháp

### Scenario 1: Access Token Bị Lộ (VD: XSS, sniffer mạng)

**Rủi ro**:
- Attacker có thể giả mạo người dùng và truy cập API trong 15 phút
- Có thể trích xuất thông tin nhạy cảm hoặc thực hiện hành động bất hợp pháp

**Giải pháp thiết kế (revoked flag)**:
```
1. Cơ chế phát hiện: 
   - Nếu phát hiện bất thường (login từ IP khác), admin có thể:
     UPDATE tokens SET revoked = true WHERE employee_id = ? AND token_type = 'ACCESS'
   
2. Cơ chế tự động:
   - Access Token có thời gian sống ngắn (15 phút), rủi ro giới hạn
   - Người dùng có thể logout để revoke tất cả token ngay lập tức
   - Hệ thống kiểm tra token.revoked=true tới database mỗi request
   
3. Ưu điểm:
   - Không cần invalidate tất cả token → không ảnh hưởng user khác
   - Có thể selective revoke (chỉ revoke access, giữ refresh)
   - Audit trail: biết chính xác token nào bị revoke và lúc nào
```

### Scenario 2: Refresh Token Bị Lộ (VD: Malware, theft)

**Rủi ro**:
- Attacker có thể lấy Access Token mới liên tục
- Có thể truy cập khác hệ thống được 7 ngày liên tục
- Rất nguy hiểm vì scope của refresh token lâu dài

**Giải pháp thiết kế (revoked flag)**:
```
1. Cơ chế phát hiện:
   - Backend có thể detect anomaly:
     * Refresh từ IP/device khác so với lần đăng nhập
     * Tần suất refresh quá cao (>5 lần/phút)
   - Ngọi phát hiện: SET revoked=true cho refresh token đó
   
2. Cơ chế thu hồi:
   - Khi logout: 
     UPDATE tokens SET revoked=true, expired=true 
     WHERE employee_id=? AND (token_type='REFRESH' OR token_type='ACCESS')
   - Tất cả token của user (cả access lẫn refresh) bị revoke
   
3. Cơ chế Refresh Token Rotation:
   - Mỗi khi refresh, cấp một refresh token mới thay vì dùng lại cái cũ
   - Old refresh token được mark expired=true
   - Nếu một token cũ được dùng → phát hiện là bị compromise!
   
4. Ưu điểm:
   - Logout ngay lập tức vô hiệu hóa tất cả các quyền truy cập
   - Có thể phát hiện sớm nếu token bị ăn cắp
   - Admin có thể xem audit log: ai logout lúc nào, token nào bị revoke
```

## Kiến Trúc Bảo Mật

### Quy trình Đăng nhập (Login)
```
Client                                  Server
  |                                        |
  |-- POST /api/auth/login ---------->    |
  |   (username, password)                 |
  |                                        |-- Kiểm tra credentials
  |                                        |-- Authenticate
  |                                        |-- Generate Access Token (15 min)
  |                                        |-- Generate Refresh Token (7 days)
  |<------- AuthResponse (with both)---    |-- Lưu vào DB: tokens (revoked=F, expired=F)
  |   tokens                               |
  |                                        |
```

### Quy trình Xác thực Request (JwtAuthenticationFilter)
```
Client                                  Server (Filter)
  |                                        |
  |-- GET /api/protected/test ,         |
  |   Authorization: Bearer <access> ---> |-- Kiểm tra Authorization header
  |                                        |-- Extract token
  |                                        |-- Verify signature & expiry
  |                                        |-- Query DB: tokens.revoked=false?
  |<-------- 401 Unauthorized -------     |-- If revoked=true → REJECT
  |   (Nếu revoked=true)                   |
  |                                        |
  |                                        |-- If valid → Set SecurityContext
  |<------- 200 OK + Protected Data ---   |-- Allow request to proceed
  |   (Nếu hợp lệ)                        |
```

### Quy trình Làm Mới Token (Refresh)
```
Client                                  Server
  |                                        |
  |-- POST /api/auth/refresh -------->   |
  |   (refreshToken)                       |
  |                                        |-- Tìm token trong DB
  |                                        |-- Kiểm tra revoked=F, expired=F
  |                                        |-- Verify signature & expiry
  |<------- REJECT 401 ---------------   |-- If invalid → ERROR
  |   (Nếu bị revoke/hết hạn)              |
  |                                        |
  |                                        |-- Generate new Access Token
  |                                        |-- Lưu vào DB
  |<------- AuthResponse -------------- |-- Return new Access Token
  |   (new access_token)                   |
```

### Quy trình Logout (Revoke All Tokens)
```
Client                                  Server (LogoutService)
  |                                        |
  |-- POST /api/auth/logout --------->   |
  |   Authorization: Bearer <access>      |
  |                                        |-- Extract username từ token
  |                                        |-- Tìm tất cả token của user:
  |                                        |   SELECT * FROM tokens 
  |                                        |   WHERE employee_id=? AND 
  |                                        |     (revoked=F OR expired=F)
  |                                        |-- Stream API: UPDATE tất cả
  |                                        |   validTokens.stream().peek(t -> {
  |                                        |     t.setRevoked(true)
  |                                        |     t.setExpired(true)
  |                                        |   }).toList()
  |                                        |-- Lưu vào DB
  |                                        |-- Clear SecurityContext
  |<------- 200 OK Logout Success ---- |
```

## Cài Đặt & Chạy

### 1. Tạo Database
```bash
mysql -u root -p < init_database.sql
```

**Thông tin đăng nhập test**:
- admin / admin123 (Admin role)
- john_doe / user123 (User role)
- jane_smith / manager123 (Manager role)

### 2. Cấu hình Database (application.properties)
```properties
spring.datasource.url=jdbc:mysql://localhost:3306/employee_management_system
spring.datasource.username=root
spring.datasource.password=
```

### 3. Chạy ứng dụng
```bash
./gradlew bootRun
# hoặc
gradle bootRun
```

Ứng dụng sẽ chạy trên `http://localhost:8080`

### 4. Test API
Sử dụng file `API_TESTS.http` với:
- IntelliJ IDEA (REST Client plugin built-in)
- VS Code (with REST Client extension)
- Postman (import requests từ file)

## Sử dụng Stream API trong Dự Án

### Ví dụ 1: Extract Roles vào Access Token
**File**: `JwtService.java`
```java
public String generateAccessToken(Employee employee) {
    Map<String, Object> extraClaims = new HashMap<>();
    extraClaims.put("roles", employee.getRoles().stream()  // Stream API
            .map(role -> role.getName())                    // Transform roles to names
            .toList());                                      // Collect to list
    return buildToken(extraClaims, employee.getUsername(), ACCESS_TOKEN_EXPIRATION);
}
```

### Ví dụ 2: Revoke All Tokens on Logout
**File**: `LogoutService.java`
```java
List<Token> revokedTokens = validTokens.stream()           // Stream tokens
        .peek(token -> {                                    // Transform each token
            token.setExpired(true);
            token.setRevoked(true);
        })
        .toList();                                          // Collect to list
tokenRepository.saveAll(revokedTokens);
```

### Ví dụ 3: Extract Authorities from Claims
**File**: `JwtAuthenticationFilter.java`
```java
List<?> rolesClaim = jwtService.extractClaim(jwt, claims -> claims.get("roles", List.class));
List<SimpleGrantedAuthority> authorities = rolesClaim.stream()  // Stream roles
        .map(role -> new SimpleGrantedAuthority(role.toString())) // Convert to Authority
        .toList();                                                 // Collect
```

## Cấu Trúc Dự Án

```
src/main/java/com/example/session20_ex1/
├── config/
│   ├── SecurityConfig.java          # Spring Security configuration
│   └── LogoutService.java           # Logout handler with token revocation
├── controller/
│   ├── AuthenticationController.java # Login, Refresh, Logout endpoints
│   └── ProtectedController.java     # Sample protected endpoints
├── dto/
│   ├── AuthResponse.java            # Response with tokens
│   ├── LoginRequest.java            # Login request DTO
│   └── RefreshTokenRequest.java     # Refresh token request DTO
├── entity/
│   ├── Employee.java                # User entity
│   ├── Role.java                    # Role entity
│   └── Token.java                   # Token tracking entity
├── repository/
│   ├── EmployeeRepository.java      # Employee data access
│   ├── TokenRepository.java         # Token data access with queries
│   └── RoleRepository.java          # Role data access
├── security/
│   ├── JwtAuthenticationFilter.java # JWT validation filter
│   ├── JwtService.java              # JWT creation & validation
│   └── EmployeeDetailsService.java  # Spring Security user details loader
└── Session20Ex1Application.java
```

## Endpoint Documentation

### 1. Login
```
POST /api/auth/login
Content-Type: application/json

Request Body:
{
  "username": "admin",
  "password": "admin123"
}

Response 200:
{
  "access_token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "refresh_token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
}
```

### 2. Refresh Token
```
POST /api/auth/refresh
Content-Type: application/json

Request Body:
{
  "refreshToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
}

Response 200:
{
  "access_token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "refresh_token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
}
```

### 3. Logout
```
POST /api/auth/logout
Authorization: Bearer <access_token>

Response 200:
{
  "message": "Logged out successfully"
}
```

### 4. Protected Resource (Sample)
```
GET /api/protected/test
Authorization: Bearer <access_token>

Response 200:
{
  "message": "This is a protected endpoint",
  "username": "admin",
  "roles": ["ROLE_ADMIN", "ROLE_USER"],
  "accessLevel": "Authenticated User"
}

Response 401 (nếu token revoked/expired):
{Empty Response}
```

## Security Best Practices Áp Dụng

1. ✅ **Stateless Architecture**: Không lưu session phía server, chỉ validate JWT
2. ✅ **Token Revocation**: Bảng Token tracking cho phép thu hồi token ngay lập tức
3. ✅ **Short-lived Access Token**: 15 phút để giới hạn rủi ro khi token bị lộ
4. ✅ **Long-lived Refresh Token**: 7 ngày nhưng được kiểm tra database mỗi lần dùng
5. ✅ **Stream API**: Tất cả xử lý collection (roles, tokens) sử dụng functional approach
6. ✅ **Password Encoding**: BCrypt cho lưu trữ mật khẩu
7. ✅ **CORS Disabled**: CSRF protection được tắt cho stateless API
8. ✅ **Audit Trail**: Lịch sử token được lưu trong database

## Kết Luận

Hệ thống bảo mật này cung cấp một giải pháp toàn diện cho việc xác thực và phân quyền trong máy chủ stateless. Thông qua việc kết hợp:
- **Access Token ngắn hạn**: Giới hạn thiệt hại nếu bị cắp
- **Refresh Token dài hạn**: Cải thiện UX không cần đăng nhập liên tục
- **Token Revocation Database**: Cho phép logout tức thời và phát hiện token bị compromise

Hệ thống đảm bảo cả hiệu suất (stateless) lẫn bảo mật (revocation tracking).

