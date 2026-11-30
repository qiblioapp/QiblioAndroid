Bu klasöre Google Play hizmet hesabı JSON anahtarınızı (ör. play-service-account.json) koyun.
Bu klasördeki dosyalar asla Git'e veya ZIP'e eklenmemelidir (.gitignore ile hariç tutulur).
.env içinde: PLAY_SERVICE_ACCOUNT_FILE=/run/secrets/qiblio/play-service-account.json

Dosyayı yalnızca sunucu kullanıcısının okuyabilmesi için (konteyner kullanıcısı UID 10001):
  sudo chown 10001:10001 play-service-account.json
  sudo chmod 400 play-service-account.json
