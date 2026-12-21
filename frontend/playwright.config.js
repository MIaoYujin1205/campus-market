import { defineConfig } from '@playwright/test'

const baseURL = 'http://127.0.0.1:18089'

export default defineConfig({
  testDir: './e2e',
  workers: 1,
  timeout: 60000,
  expect: { timeout: 10000 },
  use: {
    baseURL,
    actionTimeout: 10000,
    navigationTimeout: 15000,
    channel: process.env.PLAYWRIGHT_CHANNEL || undefined,
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
  },
  webServer: {
    cwd: '../backend',
    command: 'java -jar target/campus-market-0.0.1-SNAPSHOT.jar --spring.profiles.active=test '
      + '--server.address=127.0.0.1 --server.port=18089 --app.storage.upload-dir=./target/e2e-uploads '
      + '--app.demo-mode=true --app.seed-demo-data=true --app.security.cookie-secure=false',
    env: {
      SPRING_DATASOURCE_URL: 'jdbc:h2:mem:browser;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1',
      SPRING_DATASOURCE_DRIVER_CLASS_NAME: 'org.h2.Driver',
      SPRING_DATASOURCE_USERNAME: 'sa',
      SPRING_DATASOURCE_PASSWORD: '',
    },
    url: baseURL + '/actuator/health',
    reuseExistingServer: false,
    timeout: 90000,
  },
})
