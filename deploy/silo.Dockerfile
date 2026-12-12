# Use the maintained binary image; no Go toolchain or source compilation.
FROM pgsty/silo:RELEASE.2026-12-07T07-00-00Z@sha256:03a0c8c46c8d171499b7a7765aaea4e868b1efa6c2706b792f863ceffcf3a293
# Preserve the deployment's storage UID and initialize fresh named volumes.
RUN mkdir -p /data && chown 65532:65532 /data
USER 65532:65532
