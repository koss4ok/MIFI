package services

import (
	"bytes"
	"context"
	"encoding/json"
	"errors"
	"io"

	"github.com/minio/minio-go/v7"
	"github.com/minio/minio-go/v7/pkg/credentials"
)

type IntegrationService struct {
	client *minio.Client
	bucket string
}

func NewIntegrationService(endpoint, key, secret, bucket string, secure bool) (*IntegrationService, error) {
	if endpoint == "" {
		return nil, errors.New("S3_ENDPOINT is not configured")
	}
	client, err := minio.New(endpoint, &minio.Options{Creds: credentials.NewStaticV4(key, secret, ""), Secure: secure})
	if err != nil {
		return nil, err
	}
	return &IntegrationService{client: client, bucket: bucket}, nil
}

// Backup writes a snapshot. The bucket must be provisioned beforehand.
func (s *IntegrationService) Backup(ctx context.Context, users *UserService) error {
	data, err := json.Marshal(users.List())
	if err != nil {
		return err
	}
	_, err = s.client.PutObject(ctx, s.bucket, "users.json", bytes.NewReader(data), int64(len(data)), minio.PutObjectOptions{ContentType: "application/json"})
	return err
}

func (s *IntegrationService) ReadBackup(ctx context.Context) ([]byte, error) {
	obj, err := s.client.GetObject(ctx, s.bucket, "users.json", minio.GetObjectOptions{})
	if err != nil {
		return nil, err
	}
	defer obj.Close()
	const maxBackupSize = 10 << 20
	data, err := io.ReadAll(io.LimitReader(obj, maxBackupSize+1))
	if err != nil {
		return nil, err
	}
	if len(data) > maxBackupSize {
		return nil, errors.New("backup exceeds 10 MiB")
	}
	return data, nil
}
