# Rummy Scoreboard: Backend

[![Backend CI](https://github.com/kamal0496/rummy-scoreboard/actions/workflows/backend-ci.yml/badge.svg)](https://github.com/kamal0496/rummy-scoreboard/actions/workflows/backend-ci.yml)

A REST API for keeping score in Rummy games, built with Spring Boot and PostgreSQL. It supports **Points Rummy** and **Pool Rummy** (101, 201 or a custom limit), with elimination, rejoin, undo and automatic winner detection.

The web app that uses this API lives in the `rummy-frontend` repository.

## Features

- Create games (Points or Pool) and add players before the first round
- Record rounds: exactly one winner per round, plus drops, full count and played points
- Pool games: players are eliminated automatically when their total reaches the limit, and the game completes when one player is left
- Rejoin eliminated players
- Undo the latest round (restores eliminations and reopens a completed game)
- Complete a game manually (with an explicit winner when there is a tie) or cancel it
- Safe under concurrent use: changes to one game run one at a time, and a double-submitted round is detected
- Consistent JSON error responses (RFC 7807 problem details)

## Tech stack

| Area | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot (Web, Data JPA, Validation) |
| Database | PostgreSQL (Neon in production) |
| Build | Maven (wrapper included, no install needed) |
| Container | Docker (multi-stage build) |
| CI/CD | GitHub Actions |
| Hosting | Render (web service) and Neon (database) |

## Getting started (local)

**You need:** JDK 21 and a running PostgreSQL server.

1. **Create the database** (the name matches the default in `application.yaml`):

   ```sql
   CREATE DATABASE workspace;
   ```

2. **Create the tables** from the schema file:

   ```bash
   psql -U postgres -d workspace -f db/schema.sql
   ```

3. **Run the app:**

   ```bash
   ./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
   ```

4. **Try it:**

   ```bash
   curl localhost:8080/api/games
   # []
   ```

The app listens on port 8080. With `ddl-auto: validate`, Hibernate never changes your tables: it checks them at startup and the app refuses to start if they don't match the entities, so always create the schema from `db/schema.sql` first.

## Configuration

Defaults for local development are in `src/main/resources/application.yaml`. Any setting can be overridden with an environment variable, which is how production is configured.

| Variable | Purpose |
|---|---|
| `SPRING_DATASOURCE_URL` | JDBC address, for example `jdbc:postgresql://<host>/<database>?sslmode=require` |
| `SPRING_DATASOURCE_USERNAME` | Database user |
| `SPRING_DATASOURCE_PASSWORD` | Database password |
| `SPRING_JPA_SHOW_SQL` | `false` to keep logs short |
| `SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE` | Connection pool size (small on the free hosting plan) |
| `PORT` | Port to listen on (used by the Docker image, defaults to 8080) |

Never commit real passwords. Use environment variables or your host's secret settings.

## API

Base path: `/api/games`

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/games` | Create a game (optionally with player names) |
| `GET` | `/api/games` | List games, newest first |
| `GET` | `/api/games/{gameId}` | One game with its players |
| `POST` | `/api/games/{gameId}/players` | Add a player (only before the first round) |
| `POST` | `/api/games/{gameId}/rounds` | Submit a round of scores for all active players |
| `GET` | `/api/games/{gameId}/scoreboard` | Standings and the round-by-round grid |
| `POST` | `/api/games/{gameId}/players/{playerId}/rejoin` | Rejoin an eliminated player (pool games) |
| `POST` | `/api/games/{gameId}/complete?winnerPlayerId=` | Complete the game (the parameter is optional) |
| `POST` | `/api/games/{gameId}/cancel` | Cancel the game |
| `DELETE` | `/api/games/{gameId}/rounds/{round}` | Undo the latest round (`round` must be the latest) |

**Statuses.** Game: `STARTED`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`. Round result: `WINNER`, `PLAYED`, `FIRST_DROP`, `MIDDLE_DROP`, `FULL_COUNT`.

**Create a pool game:**

```http
POST /api/games
Content-Type: application/json

{ "name": "Friday Pool", "maxPoints": 101, "playerNames": ["Arun", "Bala", "Chitra"] }
```

Use `"maxPoints": null` for Points Rummy.

**Submit a round:**

```http
POST /api/games/1/rounds
Content-Type: application/json

{
  "scores": [
    { "playerId": 1, "score": 0,  "roundStatus": "WINNER" },
    { "playerId": 2, "score": 20, "roundStatus": "FIRST_DROP" },
    { "playerId": 3, "score": 80, "roundStatus": "FULL_COUNT" }
  ]
}
```

The response is the updated scoreboard. The round number is assigned by the server.

**Errors** use the problem-details format:

```json
{
  "title": "Business Rule Violation",
  "status": 400,
  "detail": "Exactly one player must be the WINNER of a round",
  "instance": "/api/games/1/rounds"
}
```

| Status | Meaning |
|---|---|
| 400 | Validation failed, or a game rule was broken |
| 404 | Game or player not found |
| 409 | The game was busy or modified concurrently, retry |
| 500 | Unexpected error (details only in the server log) |

## Game rules implemented

- **Points Rummy:** `maxPoints` is `null`, nobody is eliminated.
- **Pool Rummy:** a player is out when their total reaches `maxPoints` or more. When one active player remains, the game completes with that player as the winner.
- **A round** needs at least 2 active players. Every active player (and only them) must be scored, with exactly one `WINNER` who scores 0.
- **Rejoin:** only in pool games that are in progress. The rejoining player gets the highest active total plus 1, and only if that is below the limit. Rejoin replaces the player's earlier rounds with a single carry-over score.
- **Manual completion:** needs a game in progress. The lowest total wins, and a tie requires an explicit `winnerPlayerId`.
- **Undo:** removes the latest round only. Eliminations are recomputed, and a completed game is reopened. A round that contains a rejoin carry-over can't be undone.

## Concurrency and safety

- Every operation that changes a game first takes a **database row lock** on that game, so requests for the same game run one at a time (also across several app instances).
- An **identical round submitted again within 10 seconds** of the latest round is treated as a retry and returns the current scoreboard instead of recording a duplicate.
- Undo names the round it removes, so a double tap can never delete two rounds.
- Database constraints (unique player names per game, unique score per player and round) are the last line of defense.

## Database

Three tables, defined in `db/schema.sql`:

| Table | Purpose |
|---|---|
| `games` | Name, optional elimination limit, status, winner, timestamps |
| `game_players` | Players of one game, elimination flag, rejoin count |
| `scores` | One row per player per round, with the round result and points |

## Project structure

```
db/schema.sql            Database schema
Dockerfile               Multi-stage image build
.github/workflows/       CI/CD pipeline
src/main/java/...
  controller/            REST endpoints
  service/               GameService (lifecycle), RoundService (rounds, elimination, rejoin, undo, scoreboard)
  repository/            Spring Data JPA repositories
  entity/                Game, GamePlayer, Score and enums
  dto/                   Request and response records
  projection/            Query projections
  exception/             Custom exceptions and the global error handler
src/main/resources/
  application.yaml       Local defaults
```

## Testing

```bash
./mvnw verify
```

The tests start the application, so they need a PostgreSQL database with the schema loaded, exactly like the CI setup below.

## CI/CD

The workflow in `.github/workflows/backend-ci.yml` runs on every push and pull request to `main`:

1. **Build and test:** starts a temporary PostgreSQL, loads `db/schema.sql`, compiles the code and runs the tests.
2. **Deploy to Render** (pushes to `main` only, and only if step 1 passed): calls the service's deploy hook with the exact commit that was tested.

The deploy hook URL is stored as the GitHub Actions secret `RENDER_DEPLOY_HOOK`. It is never committed to the repository.

## Docker

```bash
docker build -t rummy-backend .

docker run --rm -p 8080:8080 \
  -e SPRING_DATASOURCE_URL=jdbc:postgresql://host.docker.internal:5432/workspace \
  -e SPRING_DATASOURCE_USERNAME=<user> \
  -e SPRING_DATASOURCE_PASSWORD=<password> \
  rummy-backend
```

`host.docker.internal` reaches the PostgreSQL running on your own machine (Docker Desktop on Windows and Mac).

## Deployment

The app runs on Render as a Docker web service, with the database on Neon.

- Set the environment variables from the Configuration table in the Render dashboard.
- Use Neon's **direct** (non-pooled) host and keep `?sslmode=require` in the JDBC URL.
- Run `db/schema.sql` once in Neon's SQL editor before the first deploy.
- Turn Render's auto-deploy off, because the pipeline decides when to deploy.
- On the free plan the service sleeps after about 15 minutes without traffic, and the first request afterwards takes around a minute.

## Known limitations and roadmap

- **No authentication yet.** Anyone who knows the address can create and edit games. A per-game secret key is planned.
- Rejoin does not preserve a player's earlier round history (a limitation of the current schema).
- More integration tests for the elimination, rejoin and undo rules.