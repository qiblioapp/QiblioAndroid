#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Qıblio sunucusu – rehberli kurulum (Ubuntu / Debian)
#
# Kullanım (server klasörünün içinde):   sudo bash kurulum.sh
#
# Yaptıkları: Docker'ı kurar (yoksa), .env dosyasını oluşturur, alan adını sorar, gizli
# anahtarları üretir, sunucuyu ve HTTPS'i (Caddy) başlatır, başlangıç verilerini yükler,
# ilk yöneticiyi oluşturur ve isterseniz gece yedeğini zamanlar.
# Tekrar çalıştırmak güvenlidir: mevcut anahtarları, verileri ve yöneticileri değiştirmez.
# ---------------------------------------------------------------------------
set -euo pipefail
cd "$(dirname "$(readlink -f "$0")")"

say()  { printf '\n\033[1;32m==> %s\033[0m\n' "$*"; }
warn() { printf '\033[1;33mUYARI: %s\033[0m\n' "$*"; }
fail() { printf '\n\033[1;31mHATA: %s\033[0m\n' "$*" >&2; exit 1; }

[ "$(id -u)" -eq 0 ] || fail "Bu betiği yönetici olarak çalıştırın:  sudo bash kurulum.sh"
{ [ -f docker-compose.yml ] && [ -f .env.example ]; } || fail "Betiği Qıblio'nun server klasörünün içinde çalıştırın."

get_env() { grep -E "^$1=" .env | tail -n 1 | cut -d= -f2- | tr -d '\r'; }
set_env() {
  if grep -qE "^$1=" .env; then
    sed -i "s|^$1=.*|$1=$2|" .env
  else
    printf '%s=%s\n' "$1" "$2" >> .env
  fi
}

# --------------------------------------------------------------- 1) programlar
if ! command -v curl >/dev/null 2>&1; then
  say "curl kuruluyor…"
  apt-get update -qq && apt-get install -y -qq curl
fi
if ! command -v docker >/dev/null 2>&1; then
  say "Docker kuruluyor (birkaç dakika sürebilir)…"
  curl -fsSL https://get.docker.com | sh
fi
docker compose version >/dev/null 2>&1 || fail "Docker Compose bulunamadı. Docker kurulumunu kontrol edin: docker compose version"

# --------------------------------------------------------------- 2) ayar dosyası ve alan adı
if [ ! -f .env ]; then
  cp .env.example .env
fi
chmod 600 .env

domain="$(get_env QIBLIO_DOMAIN || true)"
if [ -z "$domain" ] || [ "$domain" = "panel.alanadiniz.com" ]; then
  echo
  echo "Panelin açılacağı alan adını yazın (ör. panel.ornek.com)."
  echo "Bu alan adının DNS 'A' kaydı, bu sunucunun IP adresini göstermelidir."
  read -rp "Alan adı: " domain
  domain="$(printf '%s' "$domain" | tr -d '[:space:]' | sed -E 's#^[A-Za-z]+://##; s#/.*$##' | tr 'A-Z' 'a-z')"
  [[ "$domain" =~ ^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+$ ]] \
    || fail "Geçersiz alan adı: '$domain'. Örnek: panel.ornek.com"
  set_env QIBLIO_DOMAIN "$domain"
fi
if ! getent hosts "$domain" >/dev/null 2>&1; then
  warn "$domain henüz bir IP adresine çözümlenmiyor. Alan adınızın panelinden DNS 'A' kaydını ekleyin;"
  warn "kayıt yayılınca (genellikle birkaç dakika) HTTPS sertifikası otomatik alınır."
fi

# --------------------------------------------------------------- 3) imaj ve gizli anahtarlar
say "Sunucu hazırlanıyor (ilk seferde birkaç dakika sürer)…"
docker compose build server

secret="$(get_env QIBLIO_SECRET_KEY || true)"
datakey="$(get_env QIBLIO_DATA_KEY || true)"
if [ "${#secret}" -lt 32 ] || [ -z "$datakey" ]; then
  say "Gizli anahtarlar üretiliyor…"
  keys="$(docker compose run --rm -T --no-deps server python -m qiblio_server.keys | tr -d '\r')"
  new_secret="$(printf '%s\n' "$keys" | sed -n 's/^QIBLIO_SECRET_KEY=//p')"
  new_data="$(printf '%s\n' "$keys" | sed -n 's/^QIBLIO_DATA_KEY=//p')"
  { [ "${#new_secret}" -ge 32 ] && [ -n "$new_data" ]; } || fail "Anahtar üretilemedi."
  # Var olan veri anahtarı asla değiştirilmez (şifreli veriler ona bağlıdır).
  [ "${#secret}" -ge 32 ] || set_env QIBLIO_SECRET_KEY "$new_secret"
  [ -n "$datakey" ] || set_env QIBLIO_DATA_KEY "$new_data"
  warn ".env dosyasının bir kopyasını güvenli bir yerde saklayın: QIBLIO_DATA_KEY kaybolursa şifreli veriler okunamaz."
fi

# --------------------------------------------------------------- 4) başlatma
say "Qıblio başlatılıyor…"
docker compose up -d

printf 'Sunucunun açılması bekleniyor'
ok=0
for _ in $(seq 1 60); do
  if curl -fsS http://127.0.0.1:8000/healthz >/dev/null 2>&1; then ok=1; break; fi
  printf '.'
  sleep 2
done
echo
[ "$ok" -eq 1 ] || fail "Sunucu açılmadı. Ayrıntı için:  docker compose logs server"

# --------------------------------------------------------------- 5) başlangıç verileri
say "Başlangıç verileri yükleniyor (hepsi 'İncelemede'; onayınız olmadan yayınlanmaz)…"
docker compose exec -T server flask --app wsgi seed

# --------------------------------------------------------------- 6) ilk yönetici
echo
read -rp "Şimdi bir yönetici hesabı oluşturulsun mu? (e/h) [e]: " answer
case "${answer:-e}" in
  h|H|hayır|Hayır) ;;
  *)
    echo "Kullanıcı adı: küçük harf/rakam (ör. yonetici). Şifre: en az 12 karakter, harf ve rakam içermeli."
    echo "Şifre yazılırken ekranda görünmez; bu normaldir."
    created=0
    for _ in 1 2 3; do
      if docker compose exec server flask --app wsgi create-admin; then created=1; break; fi
      echo "Tekrar deneyelim…"
    done
    [ "$created" -eq 1 ] || warn "Yönetici oluşturulamadı. Daha sonra:  docker compose exec server flask --app wsgi create-admin"
    ;;
esac

# --------------------------------------------------------------- 7) gece yedeği
echo
read -rp "Her gece 03:15'te otomatik yedek alınsın mı? (e/h) [e]: " answer
case "${answer:-e}" in
  h|H|hayır|Hayır) ;;
  *)
    here="$(pwd)"
    cat > /etc/cron.d/qiblio-yedek <<EOF
# Qıblio gece yedeği (kurulum.sh tarafından oluşturuldu)
SHELL=/bin/bash
PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
15 3 * * * root cd "$here" && docker compose exec -T server flask --app wsgi backup >/dev/null 2>&1 && docker compose exec -T server flask --app wsgi cleanup --keep-backups 30 >/dev/null 2>&1
EOF
    chmod 644 /etc/cron.d/qiblio-yedek
    echo "Gece yedeği zamanlandı (/etc/cron.d/qiblio-yedek). Yedekleri ara sıra sunucu dışına da indirin."
    ;;
esac

say "Kurulum tamamlandı."
cat <<EOF

  Yönetim paneli : https://$domain/admin
  Sağlık denetimi: https://$domain/healthz

  • Sertifika ilk açılışta alınır; sayfa hemen açılmazsa 1-2 dakika bekleyin.
  • Giriş yaptıktan sonra Hesabım sayfasından iki adımlı doğrulamayı açın.
  • Uygulamayı bu sunucuya bağlamak için derlemede şu adresi kullanın:
        https://$domain
  • Durum:  docker compose ps        Kayıtlar:  docker compose logs --tail 50
EOF
