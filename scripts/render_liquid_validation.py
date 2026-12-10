"""Render exported Kotlin-kernel frames, distinct from the original video measurements."""
import csv
from pathlib import Path
import cv2
import numpy as np


def distance(row, prefix, x, y, facing):
    cx, cy, width, height, radius, tip = [float(row[prefix + key]) for key in ('x', 'y', 'w', 'h', 'r', 'tip')]
    vx, vy = x-cx, y-cy
    lobe=tip*np.exp(-4*(vy/(height*.5))**2)*np.clip(vx*facing/(width*.5),0,1)
    qx=np.abs(vx-facing*lobe)-width/2+radius
    qy=np.abs(vy)-height/2+radius
    return np.hypot(np.maximum(qx,0),np.maximum(qy,0))+np.minimum(np.maximum(qx,qy),0)-radius


def main():
    source=Path('app/build/reports/liquid-validation/frames.csv')
    rows=list(csv.DictReader(source.open()))
    output=Path('tools/video-reference/liquid-validation'); output.mkdir(parents=True,exist_ok=True)
    y,x=np.mgrid[:180,:540].astype(np.float32)
    sheets=[]
    for scenario in ('split','merge'):
        selected=[row for row in rows if row['scenario']==scenario]
        samples=[]
        for i,row in enumerate(selected):
            a=distance(row,'a',x,y,1);b=distance(row,'b',x,y,-1);k=float(row['k'])
            if k>1e-5:
                h=np.clip(.5+.5*(b-a)/k,0,1); d=b+(a-b)*h-k*h*(1-h)
            else:
                d=np.minimum(a,b)
            image=np.zeros((240,540,3),np.uint8);image[:]=(92,62,54)
            coverage=np.clip(.5-d,0,1)
            image[:180]=(image[:180]*(1-coverage[:,:,None])).astype(np.uint8)
            cv2.putText(image,f"Kotlin test scene: {scenario} t={float(row['time']):.3f}s",(12,205),cv2.FONT_HERSHEY_SIMPLEX,.45,(235,235,235),1,cv2.LINE_AA)
            cv2.putText(image,f"{row['phase']}  neck={float(row['neck']):.1f}px",(12,226),cv2.FONT_HERSHEY_SIMPLEX,.45,(235,235,235),1,cv2.LINE_AA)
            cv2.imwrite(str(output/f'{scenario}_{i:04d}.png'),image)
            if i in (0,4,8,12,18,24,32,40,52,68,88,120): samples.append(image)
        sheet=np.vstack([np.hstack(samples[i:i+3]) for i in range(0,len(samples),3)])
        cv2.imwrite(str(output/f'{scenario}_sheet.jpg'),sheet);sheets.append(sheet)
    print(f'{len(rows)} kernel frames rendered in {output}')


if __name__=='__main__':
    main()
