## 2.13.1

Type-check the classes that call google-cloud-tasks at compile time, so an upgrade that removes or renames a method there
fails the build instead of failing at runtime. No runtime change.

## 2.13.0

Use micronaut-utility-beans 3.0.3 (micronaut-security-utils 4.1.0): a request whose token arrives while a cold instance
is still loading the published key set waits for it instead of being rejected with 401. Start from a JDK AOT cache
trained at deploy time and compile with C1 only, so a cold instance is ready in about half the time without a burst of
compilation memory.

## 2.12.0

Fetch one app token per instance with micronaut-utility-beans 3.0.2 (secure-http-utils 3.4.0): concurrent callers share
it and it is refreshed a minute before it expires, instead of one token per concurrent request. Each instance accepts up
to 20 concurrent requests, up from App Engine's default of 10, so a normal page load stays on one instance instead of
starting new ones. Acceptance tests use secure-http-utils 3.4.0.

## 2.11.0

Upgrade to Micronaut platform 5.2.11 and Gradle 9.9.4, and run controllers on virtual threads
(`thread-selection: AUTO`), so a slow downstream call no longer holds up other requests on the instance. Libraries
aligned with the platform: micronaut-utility-beans 3.0.1.

## 2.10.0

Trust only auth's published key set for access tokens (micronaut-utility-beans 3.0.0): tokens signed with the former
shared HS512 key are refused, and the key set loads at startup and refreshes in the background, so requests never fetch
keys themselves.

## 2.9.0

Verify access tokens with the shared `TokenVerifier` (micronaut-utility-beans 2.3.0): RS256 tokens signed by a key in
auth's published key set are accepted alongside legacy HS512 tokens, which still need `signingKey`.

## 2.8.1

A schedule that fails to enqueue no longer stops the hourly sweep for the schedules after it. Reject schedules with an unsupported type or no start date instead of silently running them once or never; types are now case-insensitive and default to immediate.

## 2.8.0

Fix schedules that were missed, duplicated, or run on the wrong day: daily tasks during the 23:00 UTC hour, weekly tasks just after midnight, and runs at the edge of the hourly sweep. Each run is now enqueued as a named Cloud Task, so overlapping enqueues are de-duplicated, and updating or deleting a schedule cancels its pending run.

## 2.7.1

Fix a few bugs with versioning and passing secrets.

## 2.7.0

Update dependencies and use the versioning plugin. Add acceptance tests.  

## 2.6.0

Fix a filter burst issue when schedules are enqueued.

## 2.5.0

Upgrade to Micronaut 5.0.0, Java 25, Gradle 9.x, and latest dependencies.

## 2.4.0

Fix issue with future enqueued schedule.

## 2.3.0

Fix issue with old schedule cleanup.

## 2.2.0

Add back multitenancy support. Update dependencies.

## 2.1.0

Removed multitenancy support as it was bugged.

## 2.0.0

Make schedules id based instead of name based. Add acceptance tests.

## 1.4.0

Update micronaut and other dependencies.

## 1.3.0

Enable multi-tenancy by allowing enqueued schedules 
to request an internal token in order to authenticate with other services.

## 1.2.0

Fix issue with date serialization.

## 1.1.0

Fix issue with date serialization.

## 1.0.0

Upgrade to java 17, micronaut.

## 0.9.1

Migrate to schedule.action.trevorism.com
 
## 0.9.0

Update dependencies and deploy to github actions.

## 0.8.0

Added another cadence, weekly.

Fixed several bugs related to oddities with scheduling over a day or year break.

## 0.7.0

Provides scheduled tasks for free ;)

Allowable cadences:  Immediate (one time), Daily, Hourly

Tasks can be scheduled to start at any time (now or the future)