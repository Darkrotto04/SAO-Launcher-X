"""Which vertex of a sculpted head is hair: tests on the canonical position (between the eyes = 0, chin = y -1) and the lab colour."""
import numpy as np
REF=dict(durn=(45,30,15),rose=(78,12,15),archer=(81,18,14.4),mage=(80,6.2,7),swordf=(72,10,16),assassin=(86.9,11,13.5),paladin=(85.7,14,16),nun=(81,11.5,15),white=(82,7,8),lancer=(76,12,13),ronin=(80,11.6,17.8),bard=(77,12,24.7),demon=(81,10,14),light=(40,10,20))
def skinlike(col,ref,t=1.): return ((col[:,0]-ref[0])/26)**2+((col[:,1]-ref[1])/8)**2+((col[:,2]-ref[2])/9)**2<t
def eyes(c): return (c[:,2]>-.6)&(np.abs(np.abs(c[:,0])-.36)<.25)&(np.abs(c[:,1]-.02)<.2)
def mouth(c): return (c[:,2]>-.6)&(np.abs(c[:,0])<.36)&(c[:,1]>-.9)&(c[:,1]<-.45)
def nose(c): return (c[:,2]>-.6)&(np.abs(c[:,0])<.2)&(c[:,1]>-.55)&(c[:,1]<-.1)
# hair test on (canonical position, lab colour)
T_=dict(
rose=lambda c,L:(L[:,1]<7.5)&(L[:,0]>18)&~(eyes(c)&(c[:,0]>.05)&(c[:,1]>-.25)&(c[:,1]<.12))&~mouth(c)&~nose(c)&~(skinlike(L,REF['rose'],1.)&(np.abs(c[:,0])<.75)&(c[:,2]>-.7))&~((c[:,1]<-.95)&(L[:,0]<30)),
archer=lambda c,L:((L[:,1]<10.5)&(L[:,0]>42)&~eyes(c)|(L[:,1]>30)&(c[:,1]>.7))&~((c[:,1]<-.75)&(c[:,2]>-1.35)&(np.abs(c[:,0])<.75)),
swordf=lambda c,L:(L[:,1]>17)&(L[:,2]>17)&(L[:,0]<52)&~mouth(c)&~nose(c)&~(eyes(c)&(c[:,0]<.1))&~((c[:,1]<-.7)&(c[:,2]>-1.5)&(np.abs(c[:,0])<.5)),
assassin=lambda c,L:~((np.abs(np.abs(c[:,0])-.82)<.24)&(c[:,1]>-.42)&(c[:,1]<.3)&(c[:,2]<-.66)&(c[:,2]>-1.3)&(L[:,0]>50)&(L[:,1]<40))&~((c[:,1]<-.35)&(L[:,1]<38)&(np.abs(c[:,0])<.66))&((L[:,1]>27)|(~skinlike(L,REF['assassin'],2.2)&~(eyes(c)&(L[:,1]<27))&~mouth(c)&~nose(c))),
paladin=lambda c,L:~((L[:,2]<9)&(L[:,0]>60)&(c[:,1]<.1))&((L[:,2]>21)&(L[:,1]<15)|(L[:,2]>L[:,1]+7)&(L[:,2]>17)&(np.abs(c[:,0])>.55)|(~skinlike(L,REF['paladin'],2.)))&~(eyes(c)&(L[:,2]<15))&~mouth(c)&~nose(c)&~((c[:,1]<-.8)&(np.abs(c[:,0])<.7)&(c[:,2]>-1.3))&((c[:,1]>-.55)|(L[:,2]>11)&(L[:,1]<17)&(L[:,0]>30)),
lancer=lambda c,L:(L[:,2]<4)&~((L[:,2]<-38)&(L[:,0]<45)&(c[:,1]<-.5))&~(eyes(c)&(c[:,0]>.08))&~mouth(c)&~((c[:,1]<-.75)&(L[:,0]<40))&~((c[:,1]<-.74)&(c[:,2]<-1.1)),
white=lambda c,L:(L[:,1]<5.2)&(L[:,0]>35)&~(eyes(c)&(c[:,0]>.12))&~mouth(c)&~(c[:,1]<-.72)&~((c[:,1]<-.35)&(c[:,2]>-.75)&(c[:,0]>.35)&(np.abs(c[:,0])<.72)),
ronin=lambda c,L:((L[:,0]<42)&(L[:,2]<7)|(L[:,1]>25)&(c[:,1]>-.6)&(c[:,2]<-.4)|(L[:,1]>25)&(c[:,0]<-.8))&~(eyes(c)&(c[:,2]>-.2)&(np.abs(c[:,0]-.3)<.25)&(c[:,1]<.15))&~mouth(c)&~((c[:,1]<-1.0)&(c[:,0]>-.8)),
demon=lambda c,L:((L[:,0]<38)&(L[:,2]<7)|(np.abs(c[:,0])>.7)&(c[:,1]>.2))&~mouth(c)&~((c[:,1]<-.95)&(c[:,2]>-1.0)))
# heads that give no hair piece, only for the colours of their own hair
OWN = dict(T_,
    durn=lambda c, L: (c[:, 1] < -.25) & (L[:, 1] < 16) & (L[:, 2] > 6) & (np.abs(c[:, 0]) < 1.6) & (c[:, 2] > -.9) | (c[:, 1] < -.9) & (np.abs(c[:, 0]) < 1.0) & (c[:, 2] > -.5),
    nun=lambda c, L: (L[:, 2] > 13) & (L[:, 1] < 15) & (L[:, 0] > 40) & ~eyes(c) & ~mouth(c) & ~nose(c) & ((L[:, 2] > 19) | (np.abs(c[:, 0]) > .6) | (c[:, 1] > .3)),
    mage=lambda c, L: (L[:, 1] < 9) & ~eyes(c) & ~mouth(c) & ~nose(c) & ((c[:, 1] > .35) | (np.abs(c[:, 0]) > .62)) & (c[:, 1] < .95),
    bard=lambda c, L: (L[:, 0] < 58) & (L[:, 1] > 1.5) & (L[:, 2] > 5) & ~mouth(c) & ~nose(c) & ~(eyes(c) & (c[:, 0] > .1)) & ((L[:, 0] < 50) | (c[:, 1] > .2)) & (c[:, 1] < 1.1))
