"""Resolve moved Android string resources in JVM-only method extraction harnesses."""
from pathlib import Path
import json
import re
import xml.etree.ElementTree as ET


def inline_migration_strings(java_source):
    strings_xml = Path(__file__).resolve().parents[2] / 'res' / 'values' / 'strings.xml'
    values = {e.attrib['name']: e.text for e in ET.parse(strings_xml).getroot() if e.tag == 'string'}
    return re.sub(r'getString\(R\.string\.(nk_migration_[a-z0-9_]+)\)',
                  lambda m: json.dumps(values[m[1]], ensure_ascii=False), java_source)
