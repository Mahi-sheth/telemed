from docx import Document
from docx.shared import Inches, Pt
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.enum.section import WD_SECTION

doc = Document()
sec = doc.sections[0]
sec.top_margin = sec.bottom_margin = Inches(.7)
sec.left_margin = sec.right_margin = Inches(.8)
styles = doc.styles
styles['Normal'].font.name = 'Aptos'; styles['Normal'].font.size = Pt(10.5)
styles['Heading 1'].font.name = 'Aptos Display'; styles['Heading 1'].font.size = Pt(17)
styles['Heading 2'].font.name = 'Aptos Display'; styles['Heading 2'].font.size = Pt(13)

def h(text, level=1): doc.add_heading(text, level)
def p(text): doc.add_paragraph(text)
def bullets(items):
    for item in items: doc.add_paragraph(item, style='List Bullet')
def code(text):
    r = doc.add_paragraph().add_run(text); r.font.name='Consolas'; r.font.size=Pt(9)

t = doc.add_paragraph(style='Title'); t.alignment=WD_ALIGN_PARAGRAPH.CENTER; t.add_run('MediConnect Payment System Guide')
s=doc.add_paragraph(); s.alignment=WD_ALIGN_PARAGRAPH.CENTER; s.add_run('Beginner setup guide, testing handbook, and interview explanation')
p('This guide explains the current project honestly. The existing website lives in frontend, the original Python backend lives in backend and uses MySQL, and the new Spring Boot payment API lives in spring-backend and uses PostgreSQL plus Redis. They are separate services today; the website is not yet calling the payment API automatically.')
h('1 What Was Implemented')
bullets(['Flyway SQL migrations create patients, doctors, payments, and idempotency keys tables in PostgreSQL.', 'A payment endpoint validates input, verifies patient and doctor records, locks the patient row, deducts balance, stores a SUCCESS payment, and returns a JSON response.', 'JWT login creates a signed 15 minute token. Only a patient token can create a payment, and the patient ID in the request must match the token.', 'Redis stores idempotency responses for 24 hours and counts rate limits. PostgreSQL is used as a safe idempotency fallback when Redis is unavailable.', 'Validation, structured error responses, unit tests, integration tests, Docker files, and a GitHub Actions workflow are included.'])
h('2 Beginner Run Steps in VS Code')
p('Install VS Code, Java 17 JDK, Maven, Node.js, Docker Desktop, and Postman. Java 17 is important: the project and GitHub Actions are configured for it. Open the telemed-main folder in VS Code, then open Terminal > New Terminal.')
h('Run the existing website',2); code('cd frontend\nnode server.js')
p('Open http://localhost:3000 in a browser. This starts the existing static website server. It does not start the Java payment API.')
h('Run PostgreSQL and Redis',2); code('cd spring-backend\ndocker compose up -d postgres redis')
p('Docker Desktop must be running. PostgreSQL listens on port 5432 with database telemed, user telemed, and password telemed. Redis listens on port 6379. These development passwords must be replaced for a real deployment.')
h('Run the Spring payment API',2); code('mvn spring-boot:run')
p('Wait for Started TelemedApplication. Visit http://localhost:8080/health. On first start Flyway runs V1__init_schema.sql then V2__payments.sql. The demo patient login is patient@mediconnect.in with password patient123.')
h('3 Test the Features')
h('Login',2); code('POST http://localhost:8080/api/auth/login\nContent-Type: application/json\n\n{"email":"patient@mediconnect.in","password":"patient123"}')
p('Copy token from the response. In Postman add Authorization > Bearer Token. A token contains the user ID, role, patient ID, issue time, expiry time, and HMAC signature. The server verifies it before protected calls.')
h('Successful payment',2); code('POST http://localhost:8080/api/payments\nAuthorization: Bearer YOUR_TOKEN\nContent-Type: application/json\n\n{"idempotency_key":"payment-demo-001","patient_id":1,"doctor_id":1,"amount":500,"currency":"USD"}')
p('Expected result: 200, a UUID payment_id, SUCCESS, amount, and timestamp. The demo patient has a large development balance so repeated 500 payments can be tested without resetting the database.')
h('Idempotency',2); p('Send exactly the same request again, including idempotency_key. The API returns the same payment ID and does not deduct balance again. First it checks Redis. If Redis is unavailable or empty, it checks idempotency_keys and payments in PostgreSQL.')
h('Errors to demonstrate',2); bullets(['Set amount to -1: 400 invalid amount.', 'Set amount to 5000: 422 insufficient balance.', 'Remove Authorization: 401 unauthorized.', 'Use a non-existing doctor_id: 404 doctor not found.', 'Send 101 different payment keys for one patient in an hour: 429 rate limit exceeded with retry_after_seconds 3600.'])
h('4 Architecture and Workflow')
p('Browser or Postman sends a request. Spring Security runs JwtAuthenticationFilter first. It extracts Bearer token, verifies the HMAC signature and expiry, and puts identity and role in SecurityContext. SecurityConfig permits login and health, but requires PATIENT role for POST /api/payments. RateLimiterInterceptor then increments the IP Redis counter. PaymentController confirms the patient ID equals the JWT patient claim. PaymentService checks idempotency, patient and doctor existence, per-patient and per-doctor limits, locks the patient row with PESSIMISTIC_WRITE, subtracts balance inside one transaction, creates Payment, saves IdempotencyKey JSON, and caches the response in Redis.')
h('Why a transaction and lock matter',2); p('Without a transaction, two requests could both read balance 1000, both approve 800, and leave an incorrect balance. @Transactional makes the deduction and payment record one all-or-nothing unit. The database lock makes the second request wait until the first finishes, so it reads the new balance.')
h('Database concepts',2); p('MySQL and PostgreSQL are relational databases: data is stored in tables with rows and columns. The original Python backend schema is MySQL. The Spring payment service intentionally uses PostgreSQL because its docker-compose and Flyway migrations are PostgreSQL-focused. A primary key uniquely identifies one row; a foreign key ensures payment patient_id and doctor_id point to real records; a unique idempotency_key prevents duplicates; an index speeds up lookup. Flyway is version control for database schema: V1 is applied before V2 and records what ran in flyway_schema_history.')
h('Redis concepts',2); p('Redis is an in-memory key-value store. It is fast and supports expiry. idempotency:key stores a payment response for 24 hours. rate_limit:type:id stores a counter for one hour. Redis improves speed but is not trusted as the only payment record, so PostgreSQL provides the fallback.')
h('5 Interview Explanation')
p('Say: I implemented a separate Spring Boot payment service for a telemedicine system. I designed the payments and idempotency_keys schema with Flyway migrations, used JPA entities and repositories for persistence, and used a pessimistic lock plus @Transactional so concurrent payment requests cannot overdraw the patient balance. I added JWT authentication with a 15 minute HMAC-signed token and restricted payment creation to the authenticated patient. I used Redis for a 24 hour idempotency cache and one hour rate-limit counters, while preserving PostgreSQL as the fallback if Redis goes down. I added validation, global exception handling, unit and integration tests, JaCoCo coverage enforcement, Docker Compose for PostgreSQL and Redis, and GitHub Actions CI.')
h('6 Screenshot Checklist for README')
bullets(['Start frontend and capture http://localhost:3000 homepage.', 'Capture any login or booking page from the existing frontend.', 'Capture Postman login response with the token partly hidden.', 'Capture one SUCCESS payment response and one 422 insufficient-balance response.', 'Save as docs/screenshots/home.png, login.png, payment-success.png, and payment-error.png. Then add Markdown image links to README. Never show real passwords or full production tokens.'])
h('7 Commands to Remember')
code('cd frontend; node server.js\ncd spring-backend; docker compose up -d postgres redis\ncd spring-backend; mvn spring-boot:run\ncd spring-backend; mvn test\ncd spring-backend; mvn verify\ndocker compose down')
doc.save('docs/MediConnect Beginner Guide.docx')
