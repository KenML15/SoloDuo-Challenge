# Getting Started

## Public challenge and organizer panel

The root page is read-only for participants. Organizer actions are available at
`/admin.html` and require the `ADMIN_TOKEN` environment variable. Use a long random
value (at least 32 characters) and serve the app over HTTPS when it is reachable
outside a trusted local network. The token is held in the browser tab session and
is checked by the server on every write request; hiding admin controls in the
browser is not the security boundary.

Configure the challenge before launch:

| Environment variable | Purpose | Default |
| --- | --- | --- |
| `ADMIN_TOKEN` | Protect player changes, Riot sync, and weekly draws | Not configured (admin writes disabled) |
| `ADMIN_NAME` | Organizer label recorded on published draws | `organizador` |
| `CHALLENGE_START_DATE` | Competition start date, `YYYY-MM-DD` | Not configured |
| `CHALLENGE_DURATION_WEEKS` | Competition length | `6` |
| `CHALLENGE_BOUNTY_BONUS_POINTS` | Points awarded for surpassing the bounty target | `20` |
| `CHALLENGE_MINIMUM_WEEKLY_GAMES` | Valid SoloQ games required each week | `10` |
| `CHALLENGE_MAXIMUM_DAILY_GAMES` | Maximum SoloQ games counted each day | `5` |
| `CHALLENGE_PRIZE` | Prize text displayed on the public rules page | `Por definir` |
| `CHALLENGE_TIME_ZONE` | Time zone used for week and daily game boundaries | `America/Mexico_City` |

Add all participants and synchronize once before the competition starts. That first
successful sync establishes each participant's initial LP baseline. Riot exposes
current LP rather than LP gained for each individual match, so the daily game cap
can be enforced for valid-game counts but cannot be used to subtract LP from
individual over-limit matches. The public rules page explains this scoring limit.
Riot SoloQ match history is imported automatically during sync; old match history
outside Riot's recent match list cannot be backfilled by this application.

The weekly draw is one-time and immutable. Its audit ID, timestamp, and random
seed are published alongside the result. Existing draws created before this change
remain available but won't have audit metadata.

### Reference Documentation
For further reference, please consider the following sections:

* [Official Apache Maven documentation](https://maven.apache.org/guides/index.html)
* [Spring Boot Maven Plugin Reference Guide](https://docs.spring.io/spring-boot/4.2.1/maven-plugin)
* [Create an OCI image](https://docs.spring.io/spring-boot/4.2.1/maven-plugin/build-image.html)
* [Spring Web](https://docs.spring.io/spring-boot/4.2.1/reference/web/servlet.html)
* [Spring Data JPA](https://docs.spring.io/spring-boot/4.2.1/reference/data/sql.html#data.sql.jpa-and-spring-data)

### Guides
The following guides illustrate how to use some features concretely:

* [Building a RESTful Web Service](https://spring.io/guides/gs/rest-service/)
* [Serving Web Content with Spring MVC](https://spring.io/guides/gs/serving-web-content/)
* [Building REST services with Spring](https://spring.io/guides/tutorials/rest/)
* [Accessing Data with JPA](https://spring.io/guides/gs/accessing-data-jpa/)

### Maven Parent overrides

Due to Maven's design, elements are inherited from the parent POM to the project POM.
While most of the inheritance is fine, it also inherits unwanted elements like `<license>` and `<developers>` from the parent.
To prevent this, the project POM contains empty overrides for these elements.
If you manually switch to a different parent and actually want the inheritance, you need to remove those overrides.

