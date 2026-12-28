#!/usr/bin/env python3
"""Extend labels.tsv using USDA SR Legacy/Foundation CSV ZIP archives and saved OFF v2 records.

Usage: build_labels_v3.py SR.zip FOUNDATION.zip OFF_DIRECTORY
Sources: FDC public domain, OFF ODbL, and reviewed manufacturer labels (see docs).
A missing component stays '-'. Grades are computed in Kotlin, except versioned OFF 2023 scores.
"""
import csv, io, json, pathlib, sys, zipfile

ROOT = pathlib.Path(__file__).resolve().parents[2] / 'app/src/main/assets/foods'
plain = {d['id']: d for d in json.loads((ROOT / 'plain.json').read_text())}
# Appendix 2: starchy potatoes are excluded; fruits/vegetables/pulses are included.
# IDs refer to the specific uncombined USDA descriptions, not name matching at runtime.
fruit_veg = set('''172420 172421 173757 173800 173735 175194 175200 175203 172429 174270 168411
173944 171688 169097 167762 171711 167755 174683 169118 169124 169910 168153 167765 169092 169928 171719 169949 171705 168165 171726 168191 173941 167747
170379 169967 170393 170394 168462 168463 170457 333281 2685581 2685580 168409 170108 170427 170000 169230 169247 169291 169251 169961 169141 170419 170017 169998 169214 169986 169975 323505 168389 170383 169988 169145 169228 168448 169276 169246 169279 168558 169098 173933 171413'''.split())
fat_foods=set('173430 2262072 172430 173806 170567 170187 170162 170581 170554 169414 170562 170556 171413 172336 171412 171025'.split())
cheeses=set('328841 173417 172179 173414 170845 170847 171247 170848 173420 171241 171251 173419 172177 172178 170850 172175 173435 171248 173418'.split())
red_meat=set('171790 171791 174030 171794 174036 171799 171804 173118 171812 171811 170839 171209 168609 168611 171757 168249 168250 167829 168240 174370 172544 173864 168277 168322 173862 174582 174579'.split())
# Mixed foods with unknown actual fruit/veg/legume fraction, leave unknown rather than invent a percentage.
mixed=set('171177 171646 167542 175009 170698 321358 174648 173884 169641 168556 171009 172234 174278 171192 174524 171579 170317 170693 167575 172717 169608 175118 173708 175139 173862 174582 174579 173864 174832 175218 172475 172476 174272 170173'.split())
# Oils in fats category eligible when derived from whole edible FVL part; olive is eligible, oilseeds are not.
whole_oils={'171413'}
# Plain ML catalog has a few culinary ingredients that are not beverages.
not_beverage={'167747','170859','170173','174278'}
# Manufacturer-specific verified declaration + bounds. FVL is unknown for mixed foods.
reviewed={
 '4066447893229': ('FOOD',1051,0.5,31,0.5,None,None),
 '4104060030772': ('FOOD',254,0.2,11,0,0,None),
 '4104420230866': ('FOOD',1036,10,20,11,None,None),
 '4014400400007': ('FOOD',2183,29.1,5.9,None,0,None),
 # Alcohol-free Augustiner: manufacturer declaration; 3 g is a reviewed energy-based fibre limit, not a measured value.
 '4105250029002': ('BEVERAGE',96,0.5,0.5,None,0,False,None,None,3),
}

def value(v):
    if v is None or v == '': return '-'
    if isinstance(v,bool):return '1' if v else '0'
    return str(v)

def load_usda(paths):
    data = {}
    for path in paths:
        with zipfile.ZipFile(path) as z:
            name=next(n for n in z.namelist() if n.endswith('/food_nutrient.csv'))
            with z.open(name) as f:
                for r in csv.DictReader(io.TextIOWrapper(f)):
                    if r['fdc_id'] in plain and r['amount'] and r['nutrient_id'] in ('1003','1004','1062','1079','1008','2047','2048'):
                        data.setdefault(r['fdc_id'],{})[r['nutrient_id']]=float(r['amount'])
    return data

def built_in(code, unit, data):
    d=data.get(code,{})
    category='FAT_NUT_SEED' if code in fat_foods else 'CHEESE' if code in cheeses else 'RED_MEAT' if code in red_meat else 'BEVERAGE' if unit=='ml' and code not in not_beverage else 'FOOD'
    kcal=next((d[k] for k in ('1008','2048','2047') if k in d),None)
    energy=d.get('1062',kcal*4.184 if kcal is not None else None)
    fvl=None if code in mixed else 100 if code in fruit_veg and (category!='FAT_NUT_SEED' or code in whole_oils) else 0
    return category,energy,d.get('1004'),d.get('1003'),d.get('1079'),fvl,False if category=='BEVERAGE' else None

def off_fields(code, path):
    if not path.exists(): return None
    p=json.loads(path.read_text()).get('product',{})
    if str(p.get('code'))!=code:return None
    version=p.get('nutriscore',{}).get('2023',{})
    d=version.get('data',{}); n=p.get('nutriments',{})
    if not all(version.get(k)==1 for k in ('nutriscore_computed','nutriscore_applicable','category_available')) or version.get('preparation')!='as_sold':return None
    category='WATER' if d.get('is_water') else 'BEVERAGE' if d.get('is_beverage') else 'FAT_NUT_SEED' if d.get('is_fat_oil_nuts_seeds') else 'CHEESE' if d.get('is_cheese') else 'RED_MEAT' if d.get('is_red_meat_product') else 'FOOD'
    grade=version.get('grade','').upper(); points=version.get('score')
    if grade not in list('ABCDE') or not isinstance(points,int):return None
    def num(key):
        x=n.get(key+'_100g');return x if isinstance(x,(int,float)) and x>=0 else None
    return p,n,(category,num('energy-kj'),num('fat'),num('proteins'),num('fiber'),num('fruits-vegetables-legumes-estimate-from-ingredients'),None,grade,points)

def main():
    data=load_usda(sys.argv[1:3]); off=pathlib.Path(sys.argv[3]); path=ROOT/'labels.tsv'
    rows=['# id unit sugars saturates salt ingredients additives source [polyols sweeteners collagen/gelatin NOVA category energy-kJ fat protein fibre FVL-percent non-nutritive-sweetener OFF-2023-grade OFF-score fibre-upper-bound] (same basis per 100 g/ml; - unknown)']
    counts={}
    for line in path.read_text().splitlines():
        if line.startswith('#') or not line:continue
        f=line.split('\t')[:12]; f+=['-']*(12-len(f)); code,unit=f[:2]; source=f[7]
        if source=='usda': extra=built_in(code.removeprefix('fdc:'),unit,data)
        elif source=='reviewed': extra=reviewed[code]
        elif source=='off':
            result=off_fields(code,off/f'{code}.json')
            if result:
                p,n,extra=result
                # Replace the entire nutrient record, never attach a new score to stale nutrients.
                for i,key in enumerate(('sugars','saturated-fat','salt'),2):f[i]=value(n.get(key+'_100g'))
                f[5]=value(p.get('ingredients_n'));f[6]=value(p.get('additives_n'));f[8]=value(n.get('polyols_100g'));f[11]=value(p.get('nova_group'))
                tags=p.get('additives_tags',[]); import re
                f[9]=value(True if any(re.fullmatch(r'en:e(?:420|421|950|951|952|953|954|955|957|959|960|961|962|964|965|966|967|968|969)[a-z0-9]*',t) for t in tags) else None)
                f[10]=value(True if re.search(r'\b(?:collagen|kollagen|gelatin)',p.get('ingredients_text',''),re.I) else None)
                counts['off2023']=counts.get('off2023',0)+1
            else:extra=()
        else:extra=()
        rows.append('\t'.join(f+[value(v) for v in extra]))
    path.write_text('\n'.join(rows)+'\n');print(counts)
if __name__=='__main__':main()
