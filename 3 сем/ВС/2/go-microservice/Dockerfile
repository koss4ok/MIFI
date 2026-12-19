FROM golang:1.23-alpine AS build
WORKDIR /app
COPY go.mod go.sum ./
RUN go mod download
COPY . .
RUN CGO_ENABLED=0 go build -trimpath -ldflags="-s -w" -o /out/server .
RUN CGO_ENABLED=0 go build -trimpath -ldflags="-s -w" -o /out/init-bucket ./cmd/init-bucket

FROM alpine:3.21
RUN apk add --no-cache ca-certificates && adduser -D -u 10001 app
USER app
COPY --from=build /out/server /server
COPY --from=build /out/init-bucket /init-bucket
EXPOSE 8080
ENTRYPOINT ["/server"]
