# Licensed to the Apache Software Foundation (ASF) under one or more
# contributor license agreements.  See the NOTICE file distributed with
# this work for additional information regarding copyright ownership.
# The ASF licenses this file to You under the Apache License, Version 2.0
# (the "License"); you may not use this file except in compliance with
# the License.  You may obtain a copy of the License at
#
#      https://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.

import sys
import os
import subprocess
import configparser
from optparse import OptionParser

class2jar = dict()
jars_to_process = set()

opt_parser = OptionParser()
opt_parser.add_option("-v", "--verbose", action="store_true", dest="verbose", default=False, help="set verbosity")
opt_parser.add_option("-c", "--config", dest="config", default=os.path.join(os.path.dirname(sys.argv[0]), "android-jar.conf"), help="configuration file path")
(options, args) = opt_parser.parse_args()
if not os.path.isfile(options.config):
  sys.exit('Error! No configuration file at: ' + options.config)
config_parser = configparser.ConfigParser()
config_parser.read(options.config)
ajars_dir = config_parser.get('android-paths', 'aosp-out-dir')
stubs_jar = config_parser.get('android-paths', 'android-stubs-jar')
jarinfer = config_parser.get('jar-infer-paths', 'jar-infer-path')
wrk_dir = config_parser.get('android-model', 'wrk-dir')
astubx_file = config_parser.get('android-model', 'astubx-path')

### Finding android libraries ###
print("> Finding android libraries...")
# Since SDK 31, the directory structure mixes classes.jar and classes-header.jar files, we use
# only the former, as classes-header.jar files are missing methods' bytecode.
cmd = "find " + ajars_dir + " -name \"*.jar\" | grep -v classes-header.jar"
ajars = subprocess.Popen(cmd, stdout=subprocess.PIPE, shell=True).stdout.read().decode().splitlines()
for ajar in ajars:
  cmd = "jar tvf " + ajar + " | grep \"\\.class$\" | awk '{print $8}'"
  ajar_classes = subprocess.Popen(cmd, stdout=subprocess.PIPE, shell=True).stdout.read().decode().splitlines()
  for ajar_class in ajar_classes:
    if ajar_class in class2jar:
      if options.verbose:
        print("[Warn] Same class in multiple jars : " + ajar_class + " in " + class2jar[ajar_class] + " , " + ajar)
    else:
      class2jar[ajar_class] = ajar
cmd = "jar tvf " + stubs_jar + " | grep \"\\.class$\" | awk '{print $8}'"
ajar_classes = subprocess.Popen(cmd, stdout=subprocess.PIPE, shell=True).stdout.read().decode().splitlines()
found = 0
for ajar_class in ajar_classes:
  if ajar_class in class2jar:
    found += 1
    jars_to_process.add(class2jar[ajar_class])
  else:
    if options.verbose:
      print("[Warn] Class not found in any jar : " + ajar_class)
print(",".join(list(jars_to_process)))
print("Found " + str(found) + " / " + str(len(ajar_classes)) + " in " + str(len(jars_to_process)) + " jars")

### Running jarinfer ###
print("> Running jarinfer on android jars...")
cmd = "java -jar " + jarinfer + " -i " + ",".join(list(jars_to_process)) + " -o " + os.path.join(wrk_dir, astubx_file)
if options.verbose:
  cmd += " -dv"
print(cmd)
returncode = subprocess.call(cmd, shell=True)
sys.exit(returncode)
