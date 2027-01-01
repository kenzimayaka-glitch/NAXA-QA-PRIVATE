import xml.etree.ElementTree as ET,urllib.request,hashlib,re
google='https://dl.google.com/dl/android/maven2/'
central='https://repo.maven.apache.org/maven2/'
items="""com.android.tools.build:gradle
androidx.compose:compose-bom-alpha
androidx.navigation3:navigation3-runtime
androidx.navigation3:navigation3-ui
androidx.compose.animation:animation
androidx.compose.material3:material3
androidx.compose.material3.adaptive:adaptive
androidx.activity:activity-compose
androidx.core:core-ktx
androidx.lifecycle:lifecycle-runtime-ktx
androidx.savedstate:savedstate
androidx.navigationevent:navigationevent
androidx.credentials:credentials
androidx.camera:camera-camera2
androidx.work:work-runtime-ktx
androidx.test:runner
androidx.test.ext:junit
androidx.test.uiautomator:uiautomator
org.jetbrains.kotlin:kotlin-gradle-plugin
org.jetbrains.kotlinx:kotlinx-serialization-json""".split()
for it in items:
 g,a=it.split(':')
 url=(central if g.startswith('org.') else google)+g.replace('.','/')+'/'+a+'/maven-metadata.xml'
 with urllib.request.urlopen(url,timeout=35) as r: xml=ET.fromstring(r.read())
 v=[x.text for x in xml.findall('.//version')]
 print('META',it, v[-4:])
 if a=='gradle':
  preview=[x for x in v if re.match(r'9\.[0-9]+\.\d+-(alpha|beta|rc)\d+$',x)]
  chosen=max(preview,key=lambda x:tuple(map(int,re.findall(r'\d+',x)[:3]))+(('alpha' in x and 1 or 'beta' in x and 2 or 3),int(re.findall(r'\d+',x)[3])))
  print('ANDROID_PLUGIN',chosen)
  with open('build.gradle.kts') as f:s=f.read()
  with open('build.gradle.kts','w') as f:f.write(s.replace('9.7.0-alpha02',chosen))
