# Image generation

Create image is available from the chat screen. Enter a prompt up to 4,000 characters to generate a 1024×1024 PNG with FLUX.2 klein 4B. The price is 17.5 KAI credits per image. The existing Account setting controls purchased-credit access: free-only stays free-only; enabling Use purchased credits allows the service to use remaining free allowance first, then paid credits.

The phone uses the existing signed-in KAI account and credit-wallet selection. No AkashML key or separate AI-provider key is entered on the phone. The pending image intent is saved in encrypted account settings before dispatch and excluded from exports. Recovery keeps the original prompt, ID, wallet and free-only choice. It never automatically retries a failed image generation. Switching wallet or credit preference requires restoring the saved request's settings or explicitly clearing it.

The preview remains in the current app session. Save image opens Android's document picker and writes only to the destination selected by the user. It does not publish an Open Social post or share anything externally. The server retains an encrypted image for seven-day recovery, independently of durable billing records.

Requires the matching KAI image-enabled credit service. This source candidate must pass JVM tests, lint and assembly before release, and the release APK must retain the existing alpha signing certificate. A debug build is not an installable production update.

Validation on 2026-12-03: all 17 account JVM tests passed, including the four image-client tests; Android lint reported zero errors and 12 warnings; universal debug APK assembly passed. An initial full JVM-suite attempt lost its Gradle daemon, so it is not reported as a completed full-suite run. No physical-phone image generation, live AkashML call, or production signing was performed.
