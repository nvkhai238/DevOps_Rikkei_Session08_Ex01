# Bài 1: Sửa lỗi cấu hình chia sẻ Docker Socket (DooD)

## Phân tích lỗi

`Cannot connect to the Docker daemon at unix:///var/run/docker.sock` nghĩa là docker CLI trong job không tìm thấy daemon nào để gửi lệnh.

- Runner chạy trong container `myoung34/github-runner`. Image này có sẵn docker CLI, nhưng không có dockerd.
- Docker CLI mặc định gọi API qua Unix socket `/var/run/docker.sock`. Container có filesystem riêng, nên file socket của máy host không tự xuất hiện bên trong.
- File compose cũ ([docker-compose.broken.yml](docker-compose.broken.yml)) không có `volumes`, nên trong container không có `/var/run/docker.sock`. Lệnh `docker info`/`docker build` trong job đều lỗi.

Mô hình DooD (Docker-outside-of-Docker): không chạy daemon thứ hai trong runner mà dùng chung daemon của host bằng cách bind-mount socket:

```mermaid
flowchart LR
    GH[GitHub Actions] -- job --> R[Container runner<br/>docker CLI]
    R -- /var/run/docker.sock<br/>bind mount --> D[dockerd trên host]
    D --> I[Image menu-service<br/>nằm trên host]
    classDef g fill:#f1f5f9,stroke:#475569,color:#0f172a
    class GH,R,D,I g
```

## Cách sửa

[docker-compose.yml](docker-compose.yml) thêm đúng một mount:

```yaml
    volumes:
      - /var/run/docker.sock:/var/run/docker.sock
```

Đường dẫn hai bên giống nhau vì docker CLI trong container mặc định tìm socket ở `/var/run/docker.sock` (không cần đặt `DOCKER_HOST`).
Token đăng ký runner để trong `.env` (không commit), mẫu ở [.env.example](.env.example).

Lưu ý bảo mật: ai điều khiển được socket là có quyền root trên host. Chỉ dùng DooD cho runner riêng của repo tin cậy.

## Kiểm chứng (chạy thật)

Workflow: [.github/workflows/ci.yml](../.github/workflows/ci.yml), job chạy trên runner có label `quickbite-dood`, gồm `docker info` và `docker build` cho [menu-service](menu-service) (Dockerfile multi-stage).

1. Runner khởi động bằng `docker-compose.broken.yml` trong lab Ubuntu 24.04: job `docker-build` thất bại vì không có `/var/run/docker.sock`. Trong container, `docker info` báo `failed to connect to the docker API at unix:///var/run/docker.sock`.
2. Đổi sang `docker-compose.yml` (có mount socket), khởi động lại runner, chạy lại job: [run 49358511640](https://github.com/nvkhai238/DevOps_Rikkei_Session08_Ex01/actions/runs/49358511640), lần chạy thứ 2 Success. `docker info` thấy `Server 29.1.3 | host name rikkei-lab` (chính daemon của lab), `docker build` tạo ra `quickbite/menu-service:<sha>` trên host.

Docker 29 in lỗi kết nối theo dạng mới `failed to connect to the docker API at unix:///var/run/docker.sock`, cùng nguyên nhân với thông báo `Cannot connect to the Docker daemon` trong đề.

## Bằng chứng

- `runner_socket_fix.png`: lab, runner không có socket (job Failed, `docker info` lỗi), diff hai file compose, runner sau khi sửa thấy socket.
- `actions_docker_log.png`: log GitHub Actions của lần chạy 1 (lỗi) và lần chạy 2 (thành công), lấy bằng `gh run view --log` vì trang log cần đăng nhập.
- `actions_run_success.png`: trang run trên GitHub, trạng thái Success.
- `run-output.txt`: toàn bộ log thật.

## Chạy lại

```bash
cp .env.example .env   # dán registration token vào
docker compose up -d
docker exec quickbite-runner docker info
```
