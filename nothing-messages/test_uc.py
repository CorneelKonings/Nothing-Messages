import requests
import json

files = {'file': open('test.jpg', 'rb')}
data = {
    'UPLOADCARE_PUB_KEY': 'ea8dedb3084100dfaa69',
    'UPLOADCARE_STORE': 'auto'
}
response = requests.post('https://upload.uploadcare.com/base/', files=files, data=data)
print(response.json())
