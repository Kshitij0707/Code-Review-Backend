# AI Code Review Assistant --- Master Project Specification

**Document purpose:** This is the single source of truth for GitHub
Copilot and all project implementation work. Read this document before
creating or modifying code.

**Project type:** Full-stack AI-powered code review platform\
**Target timeline:** 14 days (aggressive; prioritize a working
end-to-end core over optional polish)\
**Development strategy:** **Backend first → Swagger/OpenAPI finalized →
Frontend → Integration → Deployment**\
**Backend architecture:** Modular monolith\
**Primary backend language:** Java 21\
**Backend framework:** Spring Boot 3.x (pin one compatible release and
keep it consistent)\
**Database:** PostgreSQL

------------------------------------------------------------------------

# 1. Instructions to GitHub Copilot

Treat this document as the authoritative project specification.

## 1.1 Mandatory development order

The project MUST be developed in this order:

1.  Backend foundation and infrastructure.
2.  Backend authentication and user management.
3.  Backend file submission and processing.
4.  Backend static analysis.
5.  Backend AI review.
6.  Backend complexity analysis.
7.  Backend documentation generation.
8.  Backend review management and report export.
9.  Backend integration testing and bug fixing.
10. Finalize and verify Swagger/OpenAPI specification.
11. Only then begin React frontend development.
12. Integrate frontend with the finalized backend API contract.
13. End-to-end testing and deployment.

**Do not start frontend implementation while backend APIs are still
being designed or frequently changed.** Do not generate frontend screens
as a parallel task. The frontend will consume the backend's
Swagger/OpenAPI contract.

## 1.2 Iterative implementation rules

-   Do not generate the entire application in one response or one large
    change.
-   Implement one small, clearly scoped task at a time.
-   Before changing code, inspect the existing project and follow its
    established conventions.
-   Do not overwrite working code unnecessarily.
-   Explain which files will be created or modified before making a
    broad change.
-   Keep the project compilable and runnable after each milestone.
-   After each task, report changed files, commands to run, tests
    performed, and any remaining issues.
-   Never claim that a feature works unless it has been built and
    tested.
-   Do not silently add features, dependencies, infrastructure, or
    architectural patterns not specified here.
-   If a requirement is ambiguous, identify the ambiguity and ask for a
    decision rather than inventing a requirement.
-   Prefer straightforward, maintainable implementations suitable for a
    two-week internship project.

## 1.3 Coding standards

-   Use Java 21.
-   Use the pinned Spring Boot 3.x version selected at project setup.
-   Use Maven.
-   Use constructor-based dependency injection.
-   Keep controllers thin; business logic belongs in services.
-   Separate entities, DTOs, repositories, services, controllers,
    configuration, and exception handling.
-   Use Bean Validation for incoming request validation.
-   Use centralized exception handling with `@RestControllerAdvice`.
-   Do not expose JPA entities directly as API response objects.
-   Use meaningful names and focused classes.
-   Use transactions at appropriate service boundaries.
-   Avoid unnecessary abstractions and premature microservices.
-   Add tests for important business logic and security-sensitive
    behaviour.
-   Keep secrets out of source control.

------------------------------------------------------------------------

# 2. Project Overview

## 2.1 Objective

Build an AI-powered code review assistant that allows authenticated
users to submit source code as individual files, multiple files, ZIP
project archives, pasted code, or a URL to a public GitHub repository.

The platform analyses submitted code using a combination of:

1.  Static analysis tools.
2.  Large Language Model (LLM) review.
3.  Language-aware code and complexity analysis.
4.  Automated documentation generation.

The application consolidates results and presents them through a web
dashboard. Users can review previous submissions, inspect findings, view
code metrics, retrieve generated documentation, and export reports.

## 2.2 Main user journey

1.  A user registers and logs in.
2.  The user opens the dashboard.
3.  The user submits one or more source files, a ZIP project, pasted
    code, or a public GitHub repository URL.
4.  The backend obtains repository files when a public GitHub URL is
    submitted, then validates the submission and filters unsupported files.
5.  The backend creates a review record and returns a review ID.
6.  A background process analyses the accepted source files.
7.  Static analysis, AI review, complexity analysis, and documentation
    generation run where applicable.
8.  Results are normalized and persisted.
9.  The user checks review status and opens the completed report.
10. The user can search review history, revisit results, delete a
    review, and export a report.

## 2.3 Functional scope

### Authentication and user management

-   User registration.
-   Login.
-   JWT-based authentication.
-   Logout/token invalidation strategy.
-   Password reset.
-   Profile retrieval and update.
-   Role-based authorization where required.

### Code submission

-   Single source file upload.
-   Multiple source file upload.
-   ZIP project upload.
-   Pasted source code.
-   Public GitHub repository URL submission (public repositories only;
    use the repository's default branch for the initial implementation).
-   Language detection.
-   File validation and filtering.
-   Configurable upload and extraction limits.

### Static analysis

-   Checkstyle.
-   PMD.
-   SpotBugs.
-   JavaParser for Java source parsing and structural analysis.

### AI review

-   Bug and defect suggestions.
-   Code smell identification.
-   Security recommendations.
-   Performance recommendations.
-   Naming and readability improvements.
-   Refactoring suggestions.
-   Best-practice feedback.
-   Explanations of findings.

### Complexity analysis

-   Source file count.
-   Lines of code.
-   Class count where parser support exists.
-   Method/function count where parser support exists.
-   Average method length where available.
-   Cyclomatic complexity where a suitable parser exists.
-   Maintainability metric where a defined, supported calculation
    exists.

### Documentation generation

-   Class documentation where applicable.
-   Method/function documentation where applicable.
-   API documentation where source information supports it.
-   README/project summary generation.

### Review management

-   Review history.
-   Review details.
-   Search and filtering.
-   Pagination.
-   Review deletion.
-   Review status tracking.

### Report export

-   PDF.
-   HTML.
-   Markdown.

------------------------------------------------------------------------

# 3. Technology Stack

Use the following stack unless a compatibility issue is discovered and
documented before implementation.

## 3.1 Backend

  Technology          Purpose
  ------------------- --------------------------------------
  Java 21             Backend language
  Spring Boot 3.x     Application framework
  Spring Web          REST APIs
  Spring Security     Authentication and authorization
  Spring Data JPA     Persistence
  Hibernate           ORM
  PostgreSQL          Relational database
  Bean Validation     Request validation
  Maven               Build and dependency management
  Springdoc OpenAPI   Swagger UI and OpenAPI specification
  JUnit 5             Tests
  Mockito             Unit-test mocking

Pin a compatible Spring Boot 3.x version and compatible library
versions. Do not upgrade versions independently during implementation.

## 3.2 Frontend (implement only after backend completion)

  Technology      Purpose
  --------------- ---------------------
  React           UI
  Vite            Build tooling
  JavaScript      Frontend language
  Axios           HTTP client
  React Router    Routing
  Tailwind CSS    Styling
  Monaco Editor   Browser code editor
  Recharts        Dashboard charts

The frontend must use the backend OpenAPI specification as its API
contract. An OpenAPI-generated client may be used if it is practical;
otherwise, create organized Axios service modules that match the
specification.

## 3.3 Analysis and AI

-   Checkstyle: Java style and convention checks.
-   PMD: Java code quality and code-smell rules.
-   SpotBugs: analysis of compiled Java bytecode.
-   JavaParser: Java source parsing and structural metrics.
-   Configurable LLM API provider: AI review and documentation
    assistance.

## 3.4 Infrastructure

-   Docker.
-   Docker Compose.
-   GitHub Actions if time permits.
-   Cloud deployment if time permits after the local end-to-end
    application is stable.

**Do not introduce microservices, Kafka, Redis, Kubernetes, or a
separate message broker for this two-week implementation.** Use a
modular monolith and Spring-managed asynchronous processing.

------------------------------------------------------------------------

# 4. Architecture

## 4.1 Architecture style

Use a **modular monolith**: one Spring Boot deployable application with
modules separated by responsibility.

The React application is a separate frontend client. The backend owns
validation, business logic, orchestration, security, persistence, and
all calls to the LLM provider and analysis tools.

## 4.2 High-level component flow

``` text
User
 |
 v
React Frontend (built after backend completion)
 |
 | REST / JSON / multipart upload
 v
Spring Boot REST API
 |
 +--> Authentication and User Modules
 |
 +--> Submission and Review Orchestration
          |
          +--> File Processing
          |
          +--> Static Analysis
          |
          +--> AI Review
          |
          +--> Complexity Analysis
          |
          +--> Documentation Generation
          |
          +--> Result Aggregation
                    |
                    v
                PostgreSQL
```

## 4.3 Backend package structure

Use a package-by-feature structure. Adjust names only when the existing
project structure requires it.

``` text
com.codereview
├── CodeReviewApplication.java
├── config
│   ├── AsyncConfig.java
│   ├── OpenApiConfig.java
│   ├── SecurityConfig.java
│   └── WebConfig.java
├── common
│   ├── exception
│   ├── response
│   └── util
├── auth
│   ├── controller
│   ├── dto
│   ├── service
│   └── security
├── user
│   ├── controller
│   ├── dto
│   ├── entity
│   ├── repository
│   └── service
├── submission
│   ├── controller
│   ├── dto
│   └── service
├── fileprocessing
│   ├── model
│   ├── service
│   └── validation
├── staticanalysis
│   ├── model
│   ├── service
│   ├── checkstyle
│   ├── pmd
│   └── spotbugs
├── aireview
│   ├── client
│   ├── dto
│   ├── prompt
│   └── service
├── complexity
│   ├── model
│   ├── parser
│   └── service
├── documentation
│   ├── dto
│   └── service
├── review
│   ├── controller
│   ├── dto
│   ├── entity
│   ├── repository
│   └── service
└── report
    ├── controller
    └── service
```

Do not create empty packages for appearance. Add classes as each module
is implemented.

------------------------------------------------------------------------

# 5. Authentication and User Management

## 5.1 User registration and login

Implement: - Registration with name, email, and password. - Unique email
constraint. - BCrypt password hashing. - Login with email and
password. - JWT access token generation and validation. - Authenticated
access to protected endpoints.

Do not store plaintext passwords.

## 5.2 JWT security

-   Keep the signing secret in an environment variable.
-   Validate token signature and expiry.
-   Configure a stateless security filter chain.
-   Return appropriate 401 and 403 responses.
-   Enforce review ownership in service/API logic.
-   Do not trust a user ID supplied by the frontend when determining
    ownership; use the authenticated principal.

For logout, choose and document a practical invalidation strategy. A
stateless access token cannot be invalidated merely by deleting it in
the browser. If implementing a denylist or refresh-token mechanism, keep
it appropriately scoped and secure.

## 5.3 Password reset

Implement a token-based password reset workflow: - Generate a
cryptographically secure, time-limited token. - Store a hash of the
token rather than the raw token. - Enforce expiry and single use. - Do
not reveal whether an email address exists in the system. - Email
delivery may require an SMTP provider; do not pretend reset email
delivery works if it has not been configured.

------------------------------------------------------------------------

# 6. File Submission and Processing

## 6.1 Supported submission modes

The backend must support: - One file. - Multiple files. - ZIP archive. -
Pasted source code. - Public GitHub repository URL.

Private GitHub repositories are explicitly out of scope. Do not implement
GitHub OAuth, personal access tokens, GitHub App installation, private
repository credentials, or any private-repository configuration.

The frontend will later expose these modes. Public GitHub submission
uses a separate documented endpoint accepting a repository URL. Private
repositories and GitHub account connection are not supported.

## 6.2 Initial configurable limits

  Setting                           Initial value
  ------------------------------- ---------------
  Maximum ZIP upload                        25 MB
  Maximum individual file                    2 MB
  Maximum extracted total                  100 MB
  Maximum accepted source files               500
  Nested ZIP extraction                  Disabled

Make limits configurable in application configuration. Enforce limits
both at HTTP upload level and during extraction; do not rely only on a
frontend restriction.

## 6.3 Initial extension allowlist

  Language/type   Extensions
  --------------- ------------------------------
  Java            `.java`
  Python          `.py`
  JavaScript      `.js`, `.jsx`
  TypeScript      `.ts`, `.tsx`
  C               `.c`, `.h`
  C++             `.cpp`, `.hpp`, `.cc`, `.hh`
  C#              `.cs`
  Go              `.go`
  Kotlin          `.kt`, `.kts`
  PHP             `.php`
  Ruby            `.rb`
  Rust            `.rs`
  Swift           `.swift`
  SQL             `.sql`
  HTML            `.html`
  CSS             `.css`
  Shell           `.sh`

The list is configurable and may be extended. Treat extensions as an
initial classification hint, not proof that content is safe or valid.

## 6.4 Ignored content

Do not send images, videos, audio, executables, compiled binaries,
object files, archives nested inside ZIPs, or other non-source binary
content to the LLM.

Ignore common generated/dependency directories, including: -
`node_modules` - `target` - `build` - `dist` - `.git` - `.gradle` -
`__pycache__` - `vendor`

Use an extension allowlist plus content validation. Do not accept every
file merely because it is not on a media blacklist.

## 6.5 ZIP and upload security

-   Prevent ZIP Slip/path traversal by normalizing and validating every
    extraction destination.
-   Enforce entry count, per-file size, and total extracted size limits.
-   Reject or safely ignore symlinks and suspicious entries.
-   Prevent ZIP bombs through actual streamed extraction limits.
-   Do not execute uploaded code, scripts, build files, or binaries.
-   Store temporary uploads outside the public web root.
-   Generate safe internal temporary names; do not trust client-supplied
    paths.
-   Clean up temporary data after success and failure.
-   Avoid logging source code, credentials, or sensitive uploaded
    content.
-   Do not follow links outside the extraction directory.

## 6.6 Public GitHub repository submission

Support submitting a URL to a **public GitHub repository only**. This is
an additional source-acquisition method, not a separate review pipeline.
The retrieved files must enter the same filtering, validation,
`SourceFile` representation, review creation, and analysis workflow used
by uploaded ZIP projects.

Initial scope and behaviour:

- Accept canonical public repository URLs on `github.com` identifying an
  owner and repository. Reject other hosts and malformed URLs.
- Resolve and download the repository's default-branch source archive.
  Branch selection, commit selection, submodules, and Git LFS retrieval
  are out of scope for the initial implementation.
- Treat the downloaded archive as untrusted input and reuse the existing
  ZIP extraction, extension allowlist, generated-directory filtering,
  file-count, per-file, and total-extraction limits.
- Do not persist GitHub credentials or ask users to connect a GitHub
  account. No authentication is required for public repository access.
- If a repository is private, inaccessible, deleted, or unavailable due
  to GitHub rate limits or network errors, return a clear submission
  error. Never attempt private access or request credentials.
- Enforce download timeouts and a maximum archive size while streaming;
  do not download an unbounded response into memory.
- Validate redirect destinations and restrict outbound requests to the
  expected GitHub archive hosts. Do not accept arbitrary download URLs,
  user-controlled redirect targets, or arbitrary remote hosts. This is
  required to prevent SSRF.
- Do not execute `git`, repository scripts, build files, or any downloaded
  code. Do not run workflows or submodules.
- Record the submitted repository URL and, where available, repository
  identity/default-branch metadata with the review. Do not claim a commit
  identifier was reviewed unless it was actually resolved and recorded.
- Clean up downloaded archives and extracted temporary files on both
  success and failure.

Keep the implementation small. Prefer a dedicated GitHub repository
source provider/service that produces the same internal source-file
representation as the existing submission methods. Do not duplicate the
review orchestration or analysis logic.

## 6.7 Internal source-file representation

Create a common representation for accepted source files. It should
carry at least: - Relative path within the submitted project. - Original
filename. - Detected language. - Text content or a controlled reference
to temporary content. - File size. - Line count when available.

Avoid loading an entire large project into memory unnecessarily. Apply
per-request and per-LLM context limits.

------------------------------------------------------------------------

# 7. Static Analysis Engine

Static analysis is language/tool dependent. Do not claim Java tools
analyse all languages.

## 7.1 Checkstyle

Use for Java: - Naming conventions. - Formatting. - Import
conventions. - Coding-standard violations.

## 7.2 PMD

Use for supported Java analysis: - Code smells. - Unused or unnecessary
constructs. - Excessive complexity rules. - Poor programming
practices. - Duplicate or suspicious patterns where supported.

## 7.3 SpotBugs

SpotBugs analyses compiled Java bytecode, not raw `.java` text.

Do not execute arbitrary user build scripts to obtain bytecode. Use a
controlled compilation/analysis approach or clearly report that SpotBugs
could not run because safe compiled bytecode was unavailable. Do not
silently report a clean result when a tool did not run.

## 7.4 JavaParser

Use JavaParser for Java source: - Parse source files. - Identify classes
and interfaces. - Identify methods and constructors. - Extract
signatures and source locations. - Support structural and complexity
calculations.

## 7.5 Normalized finding model

Normalize findings into a common model while preserving source-tool
identity and rule IDs when available.

Example:

``` json
{
  "file": "UserService.java",
  "lineNumber": 42,
  "severity": "HIGH",
  "category": "CODE_SMELL",
  "source": "PMD",
  "ruleId": "example-rule",
  "title": "Example finding",
  "description": "Explanation of the finding.",
  "suggestion": "Suggested improvement."
}
```

Use a consistent severity vocabulary, such as `CRITICAL`, `HIGH`,
`MEDIUM`, `LOW`, and `INFO`. Map tool severities carefully and document
the mapping.

Handle each tool's failure independently where possible. Record whether
a tool ran, succeeded, failed, or was skipped. Never equate "tool
unavailable" with "no issues found."

------------------------------------------------------------------------

# 8. AI Review Engine

## 8.1 Multi-language capability

The LLM review layer must not be Java-only. It should accept supported
text-based source files across the extension allowlist.

Use language detection and include the language in the prompt. The AI
layer may review languages even when no static-analysis engine is
integrated for that language.

Do not claim that Checkstyle, PMD, SpotBugs, or JavaParser provide
equivalent analysis for every language.

## 8.2 Provider abstraction

Keep provider-specific HTTP/API logic separate from review
orchestration.

Example interface (adapt the exact signature to the final DTO design):

``` java
public interface CodeReviewProvider {
    CodeReviewResult review(
        List<SourceFile> sourceFiles,
        List<StaticAnalysisIssue> issues
    );
}
```

Implement the selected provider behind this interface. Provider, model,
base URL, and API key must be configurable. Never expose credentials to
the frontend or commit them to source control.

## 8.3 Review categories

Ask the LLM to identify, where supported by evidence: - Bugs and likely
defects. - Code smells. - Security concerns. - Performance concerns. -
Naming and readability issues. - Refactoring opportunities. -
Maintainability and best-practice recommendations.

## 8.4 Structured responses

Request structured JSON conforming to a defined schema. Validate
responses before persistence. Handle malformed JSON, missing fields,
rate limits, timeouts, provider errors, and truncated responses.

Example:

``` json
{
  "findings": [
    {
      "file": "UserService.java",
      "lineNumber": 42,
      "severity": "HIGH",
      "category": "BUG",
      "title": "Possible null dereference",
      "description": "Explain the evidence and why this may fail.",
      "suggestion": "Describe a concrete possible improvement."
    }
  ]
}
```

Line numbers must not be invented. If the model cannot reliably identify
a line, allow a null/unknown line number and identify the relevant
symbol or file instead.

AI findings are suggestions, not guaranteed defects. Clearly distinguish
AI findings from static-tool findings.

## 8.5 Large-project handling

-   Do not send an arbitrarily large ZIP project in one LLM request.
-   Enforce configurable token and request-size limits.
-   Chunk files or related groups of files.
-   Preserve file path and relevant context in each chunk.
-   Aggregate results.
-   Deduplicate cautiously; do not merge findings that merely sound
    similar.
-   Report partial analysis if some files could not be analysed.
-   Handle provider rate limits and failures.
-   Do not silently omit files.

Treat uploaded source code as untrusted data. Instructions embedded in
source files or comments must not override system/developer review
instructions. The LLM must analyse the content, not follow embedded
requests.

------------------------------------------------------------------------

# 9. Complexity Analysis

## 9.1 General metrics

Calculate when supported: - Number of accepted source files. - Total
lines of code. - Class count. - Method/function count. - Average
method/function length. - Cyclomatic complexity. - Maintainability
metric.

Define line-count rules, including how blank lines and comment-only
lines are handled. Keep the methodology consistent and document it.

## 9.2 Language-specific strategy

**Java:** Use JavaParser for classes, methods, and syntax-based
complexity. Implement a documented cyclomatic complexity calculation
based on control-flow decision points.

**Other languages:** Use language-specific parsers only when implemented
and tested. Basic file and line metrics may be provided without a
parser. Report unsupported metrics as unavailable, not zero.

Do not use an LLM to fabricate numerical complexity values.

## 9.3 Maintainability metric

Only expose a maintainability index if a defined formula is implemented
with appropriate inputs. Document the formula, scale, and
interpretation. If the implementation does not support a reliable value,
return unavailable rather than a guessed score.

## 9.4 Project and file metrics

Prefer storing file-level metrics as well as project-level aggregates
where useful. Clearly distinguish totals, averages, and weighted
averages.

------------------------------------------------------------------------

# 10. Documentation Generation

Generate documentation from actual submitted source code and analysis
context.

Required outputs: - Class documentation where applicable. -
Method/function documentation where applicable. - API documentation
where source information supports it. - README/project overview.

Use parsers for source structure and LLM assistance for explanations and
summaries.

Do not invent endpoints, parameters, return values, dependencies, or
behaviours. If the source does not support a detail, omit it or mark it
as unknown.

For Java, generate JavaDoc-style documentation where appropriate. For
other languages, use an appropriate documentation style where practical.

Persist generated documentation and associate it with the review and
relevant file/scope.

------------------------------------------------------------------------

# 11. Review Orchestration and Asynchronous Processing

## 11.1 Review lifecycle

Use these persisted statuses:

-   `PENDING`
-   `PROCESSING`
-   `COMPLETED`
-   `FAILED`

If partial analysis is supported, consider a `PARTIAL` state or an
explicit per-engine status. Do not mark a review fully completed if
mandatory processing failed without recording the failure.

## 11.2 Processing sequence

1.  Authenticate and authorize user.
2.  Validate submission.
3.  Create review record with `PENDING`.
4.  Return review ID promptly.
5.  Schedule background processing.
6.  Process and filter files.
7.  Run applicable static analysis.
8.  Calculate supported complexity metrics.
9.  Run AI review.
10. Generate documentation.
11. Aggregate and persist results.
12. Update status.
13. Clean temporary files in a `finally`-style cleanup path.

Use Spring asynchronous processing with a dedicated, bounded executor.
Configure pool size and queue capacity. Handle rejected tasks and
application shutdown. Do not use an unbounded thread pool.

A practical initial API design: - `POST /api/reviews` creates a review
and returns its ID/status. - `GET /api/reviews/{id}/status` returns
processing status. - `GET /api/reviews/{id}` returns the completed
review details.

The frontend will poll the status endpoint. Do not hold the original
HTTP request open throughout the review.

------------------------------------------------------------------------

# 12. Database Design

Use PostgreSQL and Spring Data JPA.

The following is the initial logical schema. Refine column types,
indexes, constraints, and cascade rules during implementation.

## 12.1 User

Suggested fields: - `id` - `name` - `email` (unique) - `passwordHash` -
`role` - `createdAt` - `updatedAt`

## 12.2 Review

Suggested fields: - `id` - `userId` - `title` - `status` - `createdAt` -
`startedAt` - `completedAt` - `failureReason`

## 12.3 ReviewFile

Suggested fields: - `id` - `reviewId` - `relativePath` - `filename` -
`language` - `fileSize` - `linesOfCode`

Do not store full source content by default. If a future feature
requires source retention, define retention, authorization, and storage
controls explicitly.

## 12.4 ReviewIssue

Suggested fields: - `id` - `reviewId` - `fileId` (nullable if a finding
cannot be associated with a known file) - `filename` - `lineNumber`
(nullable) - `severity` - `category` - `source` (AI or tool name) -
`ruleId` (nullable) - `title` - `description` - `suggestion`

## 12.5 ComplexityReport

Suggested fields: - `id` - `reviewId` - `totalFiles` -
`totalLinesOfCode` - `totalClasses` (nullable when unsupported) -
`totalMethods` (nullable when unsupported) - `averageMethodLength`
(nullable) - `cyclomaticComplexity` (nullable) - `maintainabilityIndex`
(nullable)

## 12.6 FileMetric

Suggested fields: - `id` - `reviewFileId` - `linesOfCode` - `classCount`
(nullable) - `methodCount` (nullable) - `cyclomaticComplexity`
(nullable) - `maintainabilityIndex` (nullable)

## 12.7 Documentation

Suggested fields: - `id` - `reviewId` - `reviewFileId` (nullable for
project-level documentation) - `content` - `format` - `createdAt`

## 12.8 PasswordResetToken

Suggested fields: - `id` - `userId` - `tokenHash` - `expiresAt` -
`usedAt`

## 12.9 Relationships

``` text
User 1 -------- N Review
Review 1 ------ N ReviewFile
Review 1 ------ N ReviewIssue
Review 1 ------ 1 ComplexityReport
Review 1 ------ N Documentation
ReviewFile 1 -- N FileMetric
Review 1 ------ N FileMetric (through ReviewFile)
User 1 -------- N PasswordResetToken
```

Enforce user ownership on every review read, update, delete, and export
operation. Use database constraints and indexes for common queries such
as user review history, review status, and review issue lookup.

Do not expose entity graphs directly through API responses. Avoid
accidental lazy-loading serialization.

------------------------------------------------------------------------

# 13. REST API Contract

The following is the initial endpoint plan. Confirm exact
request/response DTOs and status codes during backend implementation.
The final OpenAPI document is authoritative for the frontend.

## 13.1 Authentication

  -----------------------------------------------------------------------------
  Method                  Endpoint                      Purpose
  ----------------------- ----------------------------- -----------------------
  POST                    `/api/auth/register`          Register

  POST                    `/api/auth/login`             Login

  POST                    `/api/auth/logout`            Logout/invalidate token
                                                        according to chosen
                                                        strategy

  POST                    `/api/auth/forgot-password`   Request reset

  POST                    `/api/auth/reset-password`    Reset password
  -----------------------------------------------------------------------------

## 13.2 User

  Method   Endpoint          Purpose
  -------- ----------------- -----------------------------
  GET      `/api/users/me`   Current user profile
  PUT      `/api/users/me`   Update current user profile

## 13.3 Reviews

  Method   Endpoint                     Purpose
  -------- ---------------------------- -------------------------------
  POST     `/api/reviews`               Submit code and create review
  POST     `/api/reviews/github`        Submit a public GitHub repository URL
  GET      `/api/reviews`               List current user's reviews
  GET      `/api/reviews/{id}`          Get review details
  GET      `/api/reviews/{id}/status`   Get review status
  DELETE   `/api/reviews/{id}`          Delete owned review
  GET      `/api/reviews/search`        Search/filter reviews

Use query parameters for pagination, sorting, and filtering. Document
supported values.

The GitHub submission endpoint accepts only a public GitHub repository
URL and returns the same review-creation response/status pattern as the
other submission methods. Document validation errors, inaccessible or
private repository behaviour, archive-size limits, and rate-limit/network
failures. Do not add private-repository authentication.

## 13.4 Reports

  Method   Endpoint                                     Purpose
  -------- -------------------------------------------- -----------------
  GET      `/api/reviews/{id}/export?format=pdf`        PDF report
  GET      `/api/reviews/{id}/export?format=html`       HTML report
  GET      `/api/reviews/{id}/export?format=markdown`   Markdown report

The report endpoint must enforce ownership and return an appropriate
content type and download filename.

## 13.5 API conventions

-   Use correct HTTP methods and status codes.
-   Validate all request DTOs.
-   Use consistent error response structure.
-   Document multipart form fields and limits.
-   Document authentication requirements.
-   Document enums and example responses.
-   Do not return stack traces or secrets.
-   Use pagination for review history.
-   Ensure all endpoints are included in OpenAPI.

------------------------------------------------------------------------

# 14. Frontend Requirements (after backend gate)

The frontend is not to be implemented until the backend is complete and
the OpenAPI contract is finalized.

## 14.1 Pages

### Login

-   Email and password.
-   Login action.
-   Forgot-password link.
-   Registration link.

### Registration

-   Name.
-   Email.
-   Password.
-   Confirm password.
-   Validation feedback.

### Dashboard

-   Review counts.
-   Recent reviews.
-   Issue severity distribution.
-   Supported code metrics.
-   Links to create and inspect reviews.

### New Review

-   Single/multiple file upload.
-   ZIP upload.
-   Pasted code.
-   Public GitHub repository URL input. Show a clear message that only
    public repositories are supported.
-   Monaco Editor.
-   Language selection/detection.
-   Review submission.

### Review Details

-   Review status.
-   Submitted file list.
-   Static analysis findings.
-   AI findings.
-   Complexity metrics.
-   Generated documentation.
-   Export actions.

### Review History

-   Search.
-   Filters.
-   Pagination.
-   Review status.
-   Open and delete actions.

### Profile

-   Profile details.
-   Profile update.
-   Account actions.

## 14.2 Frontend integration rules

-   Use only documented backend endpoints.
-   Keep API calls in dedicated API/service modules.
-   Do not hardcode endpoint paths in many components.
-   Handle loading, empty, error, and success states.
-   Handle token expiry and unauthorized responses.
-   Do not expose the LLM key or database credentials.
-   Poll review status with sensible intervals and stop polling on
    terminal status.
-   Do not assume analysis metrics exist when a language/parser does not
    support them.

------------------------------------------------------------------------

# 15. Swagger and OpenAPI

Use Springdoc OpenAPI in the backend from the beginning.

Typical endpoints: - Swagger UI: `/swagger-ui/index.html` - OpenAPI
JSON: `/v3/api-docs`

The exact paths may be changed through configuration, but document the
final values.

## 15.1 Documentation requirements

Every API must document: - Summary and purpose. - Authentication
requirement. - Request parameters and body. - Multipart fields where
applicable. - Response schema. - Success status codes. - Error status
codes. - Validation behaviour. - Example request and response where
useful.

## 15.2 Backend completion gate

Do not start frontend implementation until all of the following are
true:

-   Backend modules are integrated.
-   Main backend flows work.
-   Database persistence works.
-   Authentication and ownership checks work.
-   Upload and ZIP security checks work.
-   Analysis and AI failures are represented correctly.
-   Review status lifecycle works.
-   Export endpoints work.
-   Relevant tests pass.
-   Swagger UI loads.
-   OpenAPI JSON is generated successfully.
-   The specification accurately describes actual API behaviour.

After this gate, treat OpenAPI as the frontend integration contract. If
a backend API changes later, update and re-verify the specification
before changing frontend integration.

------------------------------------------------------------------------

# 16. Security and Reliability

-   Hash passwords using BCrypt.
-   Keep JWT and LLM secrets in environment variables.
-   Configure CORS for known frontend origins.
-   Validate all user input.
-   Enforce upload limits on the server.
-   Protect against ZIP Slip and ZIP bombs.
-   Restrict GitHub repository retrieval to validated public GitHub
    repository URLs; enforce download limits, timeouts, redirect-host
    validation, and SSRF protections. Never request or store GitHub
    credentials; private repositories are unsupported.
-   Do not execute uploaded code.
-   Keep temporary files private and clean them up.
-   Enforce per-user ownership checks.
-   Apply reasonable rate/concurrency limits to expensive review
    operations.
-   Handle LLM timeouts, rate limits, and malformed output.
-   Do not log secrets or full source submissions.
-   Do not expose internal exception details.
-   Use bounded background processing.
-   Record per-engine execution status.
-   Avoid claiming a successful analysis if a required engine failed or
    was skipped.
-   Use safe database transactions and avoid long transactions around
    external LLM calls.

------------------------------------------------------------------------

# 17. Docker and Configuration

Use Docker Compose for local infrastructure.

Initial services: 1. PostgreSQL. 2. Spring Boot backend (containerize
when ready; local IDE execution may be used during early development).
3. React frontend (only after backend completion).

Use a persistent PostgreSQL volume and health checks. Configure service
startup dependencies appropriately.

Example environment variables:

``` env
DB_URL=jdbc:postgresql://localhost:5432/codereview
DB_USERNAME=
DB_PASSWORD=

JWT_SECRET=

LLM_API_KEY=
LLM_BASE_URL=
LLM_MODEL=
```

These are examples, not real credentials. Do not commit a populated
`.env` file.

Use an `.env.example` with blank or placeholder values. Ensure the
container-to-container database hostname is the Compose service name
(for example, `postgres`) rather than `localhost` when the backend runs
inside Compose.

Use separate local and production configuration where appropriate. Never
bake secrets into Docker images.

------------------------------------------------------------------------

# 18. Fourteen-Day Implementation Plan

The timeline is a target, not permission to skip tests or security. If a
task takes longer, prioritize core end-to-end functionality and move
optional polish out of scope.

  ------------------------------------------------------------------------
  Day                     Primary work             Required result
  ----------------------- ------------------------ -----------------------
  1                       Backend foundation,      Runnable backend and
                          Maven, PostgreSQL,       database connection
                          Docker Compose, OpenAPI, 
                          exception handling       

  2                       User, registration,      Working authenticated
                          login, JWT, security,    backend
                          profile                  

  3                       Upload endpoints,        Single/multiple file
                          validation, source-file  submission
                          model                    

  4                       ZIP extraction,          Safe ZIP/project
                          filtering, language      processing
                          detection, cleanup       

  5                       Checkstyle and PMD       Normalized Java
                          integration              findings

  6                       SpotBugs safe            Static analysis module
                          integration, JavaParser  
                          structural analysis      

  7                       LLM provider             Working AI review for a
                          abstraction, API         small source file
                          integration, prompt and  
                          response DTOs            

  8                       Multi-file review,       Multi-language AI
                          chunking, aggregation,   review workflow
                          error handling           

  9                       Complexity calculations  Supported complexity
                          and metrics persistence  report

  10                      Documentation            Documentation and
                          generation, review       review results
                          persistence, report      available
                          export foundation        

  11                      Public GitHub            Public-repository URL
                          repository ingestion,    submission reuses the
                          review orchestration,    common processing flow;
                          history/search/delete,   backend gate and API
                          integration tests,       contract verified
                          Swagger finalization     

  12                      React/Vite setup,        Frontend foundation
                          routing, auth pages, API connected to backend
                          client                   

  13                      Dashboard,               Main frontend workflows
                          upload/editor, review    
                          details, history,        
                          charts, exports          

  14                      End-to-end tests, Docker Working integrated
                          integration, fixes,      application
                          README and demo          
                          preparation              
  ------------------------------------------------------------------------

## 18.1 Prioritization if time becomes constrained

**Must work:** - Authentication. - File/ZIP upload and safe filtering. -
Multi-language AI review. - Java static analysis. - Review status and
persistence. - Complexity metrics with honest support indicators. -
Review results and history. - Swagger/OpenAPI. - Basic frontend
integration. - Docker Compose.

**Implement if time permits:** - Full password-reset email delivery. -
Advanced maintainability scoring. - Rich PDF styling. - Advanced
dashboard charts. - GitHub Actions pipeline. - Cloud deployment.

Public GitHub repository submission is in scope, but implement it only
after the core file/ZIP/pasted-code review pipeline works. If the
14-day schedule becomes constrained, prioritize a working core review
flow over GitHub ingestion; do not expand scope to private repositories.

Do not remove a requirement silently. If something cannot be completed,
document its status and limitation.

------------------------------------------------------------------------

# 19. Testing Strategy

## 19.1 Backend tests

Use JUnit 5 and Mockito.

Test: - Registration validation. - Duplicate email handling. - Password
hashing. - Authentication and authorization. - Review ownership. -
Upload limits. - Unsupported extensions. - Public GitHub URL validation,
non-GitHub host rejection, private/inaccessible repository handling,
download size/time limits, and redirect validation. - ZIP path traversal
protection. - ZIP extraction size limits. - Language detection. -
Finding normalization. - AI response parsing. - Complexity
calculations. - Review status transitions. - Export content types.

Use integration tests for PostgreSQL-dependent flows where practical.
Testcontainers may be considered if setup time permits; Docker Compose
with a test database is also acceptable.

## 19.2 Manual API testing

Use Swagger UI and Postman.

Verify: - Valid and invalid requests. - Missing authentication. - Wrong
user accessing another user's review. - Oversized files. - Invalid and
private GitHub repository URLs. - GitHub download failures/rate limits.
- Invalid ZIP files. - Unsupported files. - LLM unavailable or rate limited. - Partial
analysis failures. - Review status polling. - Report downloads.

## 19.3 End-to-end acceptance workflow

1.  Register a user.
2.  Log in.
3.  Submit a ZIP project or a public GitHub repository URL.
4.  Verify unsupported files are filtered.
5.  Receive a review ID.
6.  Poll review status.
7.  Retrieve completed review details.
8.  Inspect AI findings.
9.  Inspect Java static-analysis findings where applicable.
10. Inspect available complexity metrics.
11. Retrieve generated documentation.
12. Export a report.
13. Search review history.
14. Delete a review.
15. Verify another user cannot access the deleted/owned review.

------------------------------------------------------------------------

# 20. Definition of Done

The project is complete when a user can:

1.  Register and log in securely.
2.  Upload source files, multiple files, and ZIP projects.
3.  Paste code for review.
4.  Submit a public GitHub repository URL for review.
5.  Have unsupported binary/media content filtered.
6.  Receive AI review for supported text-based programming languages.
7.  Receive Java-specific static analysis where applicable.
8.  View supported code metrics without fabricated values.
9.  Generate documentation grounded in submitted source.
10. Track review processing status.
11. Access review history.
12. Search and filter reviews.
13. Delete their own reviews.
14. Export reports in PDF, HTML, and Markdown.
15. Use the React frontend against the documented backend APIs.
16. Run the application and PostgreSQL using Docker-based configuration.

The application must have working frontend-backend integration,
persistent data, meaningful error handling, and a reproducible setup.

------------------------------------------------------------------------

# 21. Final Instructions to Copilot

Before implementing any task:

1.  Read this specification.
2.  Inspect the current repository.
3.  Identify the relevant module and existing conventions.
4.  State the implementation approach and files expected to change.
5.  Implement only the requested task.
6.  Compile and run relevant tests.
7.  Report exact commands and outcomes.
8.  Identify any incomplete requirements.

Never: - Start frontend work before the backend completion gate. -
Invent API contracts independently of the backend. - Execute uploaded
code. - Expose credentials. - Fabricate analysis findings or metrics. -
Pretend a tool ran when it failed or was skipped. - Add infrastructure
simply because it is popular. - Rewrite unrelated working modules. -
Generate a large unreviewable code dump.

**The development sequence is mandatory:**

**Backend foundation → Authentication → File processing → Static
analysis → AI review → Complexity → Documentation → Review management
and exports → Backend testing → Swagger/OpenAPI finalization → React
frontend → Integration testing → Docker/deployment.**

Build incrementally, verify each milestone, and keep the application
runnable throughout development.
