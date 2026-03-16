# GitHub Access Report Service

A Spring Boot service that shows which users have access to which repositories in a GitHub organization.

## Assignment Submission

[Google Doc](https://docs.google.com/document/d/16lhTc_T58-GIyyd9ypK5d-11ChaKT-Zz5ooAT1pMdwk/edit?usp=sharing)

## What it does

Connects to GitHub, fetches all repositories in an organization, and returns a JSON report showing each user and their access level to every repository.

## Requirements

- Java 17+
- Maven 3.9+
- A GitHub Personal Access Token

## Setup

**1. Get a GitHub Token**

Go to GitHub → Settings → Developer settings → Personal access tokens → Generate new token (classic)

Select these scopes:
- `repo`
- `read:org`

**2. Add your token**

Open `src/main/resources/application.yml` and replace the token value:

```yaml
github:
  api:
    token: your_token_here
```

**3. Run the app**

```bash
mvn spring-boot:run
```

App starts on `http://localhost:8080`

## How to use

```
GET http://localhost:8080/api/v1/orgs/{org-name}/access-report
```

**Example:**
```
GET http://localhost:8080/api/v1/orgs/my-org/access-report
```

**Example Response:**
```json
{
  "organization": "my-org",
  "summary": {
    "totalRepositories": 3,
    "totalUsers": 2,
    "totalAccessEntries": 5,
    "generationTimeMs": 1200
  },
  "userAccessMap": {
    "alice": [
      {
        "repositoryName": "backend-api",
        "visibility": "private",
        "permission": "admin"
      }
    ],
    "bob": [
      {
        "repositoryName": "backend-api",
        "visibility": "private",
        "permission": "read"
      }
    ]
  }
}
```

## API Docs

Swagger UI available at: `http://localhost:8080/swagger-ui.html`

## Design Decisions

- **Parallel fetching**: collaborators for all repositories are fetched concurrently to handle orgs with 100+ repos efficiently
- **Caching**: reports are cached for 10 minutes to avoid repeated API calls
- **Auto-pagination**: automatically handles GitHub's paginated responses
- **Token required**: GitHub's collaborator API requires authentication; unauthenticated requests are rejected
