import { spawnSync } from "node:child_process";
import { existsSync } from "node:fs";
import { join } from "node:path";

const task = process.argv[2];
if (!task) {
  console.error("Missing Gradle task. Example: node scripts/gradle-runner.mjs test");
  process.exit(1);
}

const gradleWrapper = join(process.cwd(), "gradlew");
const hasWrapper = existsSync(gradleWrapper);

const tryRun = (command, args) => {
  const result = spawnSync(command, args, { stdio: "inherit" });
  if (result.error) return false;
  process.exit(result.status ?? 1);
};

if (hasWrapper) {
  tryRun("sh", [gradleWrapper, task]);
}

const gradleCheck = spawnSync("gradle", ["-v"], { stdio: "ignore" });
if (gradleCheck.status === 0) {
  tryRun("gradle", [task]);
}

console.error(
  [
    "No Gradle runner found.",
    "Install Gradle globally, or generate the wrapper from Android Studio.",
    "Then run: npm run dev"
  ].join(" ")
);
process.exit(1);
