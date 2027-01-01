#!/usr/bin/env python3
"""Full-body costumes for the player, made from static character sculptures (sources in godot/costumes/CREDITS.txt).

  make_costumes.py <folder with <name>_d.glb> <out folder> [names]

<name>_d.glb is the sculpture after costume_decimate.py: about 40,000 faces, height 1, feet at y = 0, facing +Z, left = +X.
The sculptures have no skeleton, so the joints are given by hand (JOINTS). Each mesh is
  - split into the costume, its own head (face, hair, hat, helmet) and props held in the hands (removed),
  - given skin weights for the VRoid bones: every vertex follows the bone that is nearest along the surface, smoothed,
  - written in its own pose. The bind pose is that pose, so nothing is distorted while the character stands.
The whole figure is used, head and hair included, and only for characters of the same sex. The face takes the skin colour of the body.
The joint positions go into <name>.json; vroid.gd moves the bones of the VRoid skeleton there while the costume is worn.

Vertex colour: r = loose cloth or hair (sways), g = skin (takes the player's skin colour), b = 1 - ambient weight (unused).
"""
import io, json, math, os, subprocess, sys
import numpy as np

B = "J_Bip_"
AXIS = {"UpperArm": (1, 0, 0), "LowerArm": (1, 0, 0), "Hand": (1, 0, 0), "UpperLeg": (0, -1, 0), "LowerLeg": (0, -1, 0), "Foot": None}


def sym(c, **k):
    """Joints of a symmetric figure: x measured from the centre c; only the left side is given."""
    return {"C": c, **k}


def blade(p, a, b, grip, edge):
    """A weapon along a-b: everything close to the axis before the hand (grip) and after it (edge)."""
    a, b = np.array(a), np.array(b); d = (b - a) / np.linalg.norm(b - a); t = (p - a) @ d
    r = np.linalg.norm(p - a - t[:, None] * d, axis=1)
    return (t < grip[0]) & (r < grip[1]) | (t > edge[0]) & (r < edge[1])


CFG = {
    "knight": {
        "sex": "m", "j": {
            "Hips": (.012, .575, .085), "Spine": (.012, .63, .085), "Chest": (.012, .69, .08), "UpperChest": (.012, .755, .075), "Neck": (.01, .855, .08), "Head": (.01, .885, .085),
            "L_Shoulder": (.035, .825, .075), "L_UpperArm": (.125, .81, .075), "L_LowerArm": (.175, .665, .075), "L_Hand": (.205, .535, .105), "L_Tip": (.212, .47, .13),
            "R_Shoulder": (-.015, .825, .075), "R_UpperArm": (-.11, .81, .075), "R_LowerArm": (-.165, .665, .075), "R_Hand": (-.205, .535, .105), "R_Tip": (-.212, .47, .13),
            "L_UpperLeg": (.065, .545, .09), "L_LowerLeg": (.108, .31, .09), "L_Foot": (.125, .075, .045), "L_ToeBase": (.13, .03, .12),
            "R_UpperLeg": (-.045, .545, .09), "R_LowerLeg": (-.085, .31, .09), "R_Foot": (-.115, .075, .045), "R_ToeBase": (-.12, .03, .12)},
        "head": [(.01, .93, .09, .055)], "body": [(.01, .81, .12, .04), (-.06, .86, .05, .03), (.08, .86, .05, .03), (.01, .83, 0, .05), (.01, .72, .12, .06)], "prop": [],
        "cloth": (.56, .085), "hair_loose": 0.0, "torso": 1.75, "tabard": (.012, .034, .12)},
    "assassin": {
        "sex": "f", "j": {
            "Hips": (-.04, .585, .045), "Spine": (-.04, .625, .045), "Chest": (-.038, .675, .04), "UpperChest": (-.036, .73, .035), "Neck": (-.035, .80, .025), "Head": (-.035, .845, .035),
            "L_Shoulder": (-.015, .785, .025), "L_UpperArm": (.04, .775, .025), "L_LowerArm": (.095, .645, .03), "L_Hand": (.14, .535, .035), "L_Tip": (.165, .49, .045),
            "R_Shoulder": (-.055, .785, .025), "R_UpperArm": (-.113, .775, .025), "R_LowerArm": (-.155, .645, .03), "R_Hand": (-.205, .535, .035), "R_Tip": (-.235, .49, .045),
            "L_UpperLeg": (.01, .545, .05), "L_LowerLeg": (.062, .31, .05), "L_Foot": (.105, .085, .02), "L_ToeBase": (.11, .025, .075),
            "R_UpperLeg": (-.09, .545, .05), "R_LowerLeg": (-.125, .31, .05), "R_Foot": (-.163, .085, .02), "R_ToeBase": (-.17, .025, .075)},
        "head": [(-.035, .91, .03, .055), (-.11, .9, -.02, .05), (-.25, .66, -.06, .07), (-.16, .80, -.06, .05), (-.24, .57, -.06, .035)],
        "body": [(-.035, .785, .075, .035), (-.035, .79, -.02, .03), (.2, .7, .0, .1), (.28, .6, 0, .1), (-.04, .7, .05, .06), (-.14, .7, .03, .025), (-.19, .57, .035, .03)],
        "prop": [], "cut": lambda p, c: (p[:, 1] < .478) & (p[:, 1] > .36) & ((p[:, 0] > .168) | (p[:, 0] < -.238)) & (p[:, 2] > .0),
        "ribbon": lambda p: (p[:, 0] - .05) / .22 * ((p[:, 0] > .05) & (p[:, 1] > .45)),      # loose end of the scarf
        "cloth": (.56, .06), "hair_loose": 1.0},
    "archer": {
        "sex": "f", "j": {
            "Hips": (0, .585, .085), "Spine": (0, .635, .088), "Chest": (0, .69, .085), "UpperChest": (0, .75, .075), "Neck": (0, .825, .06), "Head": (0, .87, .075),
            "L_Shoulder": (.02, .81, .06), "L_UpperArm": (.085, .80, .06), "L_LowerArm": (.175, .69, .065), "L_Hand": (.235, .60, .085), "L_Tip": (.285, .535, .10),
            "R_Shoulder": (-.02, .81, .06), "R_UpperArm": (-.085, .80, .06), "R_LowerArm": (-.175, .69, .065), "R_Hand": (-.235, .60, .085), "R_Tip": (-.285, .535, .10),
            "L_UpperLeg": (.055, .555, .09), "L_LowerLeg": (.07, .345, .105), "L_Foot": (.075, .075, .065), "L_ToeBase": (.075, .03, .125),
            "R_UpperLeg": (-.055, .555, .09), "R_LowerLeg": (-.07, .345, .105), "R_Foot": (-.075, .075, .065), "R_ToeBase": (-.075, .03, .125)},
        "head": [(0, .93, .08, .05), (-.07, .75, -.015, .018), (-.08, .68, -.03, .018), (-.095, .60, -.035, .018), (-.06, .82, .0, .015), (-.115, .52, -.035, .02)],
        "body": [(0, .83, .09, .02), (0, .84, .035, .02), (0, .75, .1, .06), (0, .75, .04, .05), (-.07, .8, .07, .03), (-.05, .62, .06, .04), (-.1, .45, .02, .03)], "prop": [],
        "cloth": (.57, .052), "tone": (.80, .74, .68), "hair_loose": 1.0, "fingers": True, "tabard": (0., .03, .11)},
    "mage": {
        "sex": "f", "j": {
            "Hips": (-.005, .53, .035), "Spine": (-.005, .575, .045), "Chest": (-.005, .635, .05), "UpperChest": (-.005, .70, .04), "Neck": (-.005, .765, .035), "Head": (-.005, .80, .045),
            "L_Shoulder": (.015, .745, .03), "L_UpperArm": (.08, .73, .03), "L_LowerArm": (.14, .605, .045), "L_Hand": (.205, .53, .095), "L_Tip": (.275, .485, .135),
            "R_Shoulder": (-.025, .745, .03), "R_UpperArm": (-.09, .73, .03), "R_LowerArm": (-.13, .645, .05), "R_Hand": (-.158, .715, .15), "R_Tip": (-.185, .765, .195),
            "L_UpperLeg": (.045, .49, .035), "L_LowerLeg": (.04, .27, .055), "L_Foot": (.02, .06, -.03), "L_ToeBase": (.02, .025, .02),
            "R_UpperLeg": (-.055, .49, .035), "R_LowerLeg": (-.05, .27, .055), "R_Foot": (-.02, .06, -.05), "R_ToeBase": (-.02, .025, 0.)},
        "head": [(0, .88, .04, .08), (0, .96, -.02, .05), (0, .74, -.075, .06), (.05, .70, -.07, .05), (-.05, .70, -.07, .05), (.06, .78, .045, .02), (-.065, .78, .045, .02), (-.115, .74, -.045, .02), (-.11, .70, -.045, .02), (-.095, .655, -.045, .015)],
        "body": [(0, .7, .1, .06), (.1, .68, .0, .04), (-.12, .66, .02, .02), (0, .62, .0, .05), (-.005, .765, .07, .015), (-.155, .70, .135, .02), (-.168, .738, .165, .016)],
        "prop": [(-.2, .8, .2, .035), (-.25, .82, .2, .05), (-.1, .79, .15, .04), (-.16, .81, .2, .05)], "colour": 2.5, "cut": lambda p, c: (p[:, 2] > .095) & ((p[:, 0] < -.10) | (p[:, 0] < -.055) & (p[:, 1] > .745)) & (p[:, 1] > .69) & ~((c[:, 0] > 58) & (seg_dist(p, np.array((-.158, .70, .14)), np.array((-.20, .755, .20)))[0] < .036)),
        "cloth": (.50, .0), "hair_loose": .7, "fingers": True},
    "paladin": {
        "sex": "f", "j": {
            "Hips": (.025, .585, .02), "Spine": (.035, .63, .03), "Chest": (.045, .685, .03), "UpperChest": (.045, .75, .02), "Neck": (.03, .835, .005), "Head": (.01, .875, .01),
            "L_Shoulder": (.055, .815, .0), "L_UpperArm": (.115, .795, -.015), "L_LowerArm": (.15, .675, -.02), "L_Hand": (.2, .57, .02), "L_Tip": (.21, .51, .04),
            "R_Shoulder": (-.005, .815, .005), "R_UpperArm": (-.065, .795, .015), "R_LowerArm": (-.11, .685, .02), "R_Hand": (-.172, .58, .078), "R_Tip": (-.188, .51, .092),
            "L_UpperLeg": (.065, .545, .03), "L_LowerLeg": (.02, .33, .1), "L_Foot": (.045, .085, .11), "L_ToeBase": (.05, .025, .165),
            "R_UpperLeg": (-.02, .545, .015), "R_LowerLeg": (.0, .33, -.01), "R_Foot": (-.03, .085, -.125), "R_ToeBase": (-.035, .025, -.08)},
        "head": [(.0, .92, .03, .06), (0, .96, -.03, .05), (-.16, .74, -.1, .06), (.16, .74, -.13, .06), (-.2, .66, -.1, .05), (.2, .7, -.12, .05), (-.1, .8, -.07, .03), (.1, .8, -.1, .03), (0, .84, -.07, .025)],
        "body": [(.045, .75, .1, .05), (.03, .8, .04, .025), (.045, .68, .03, .07), (.12, .8, -.01, .035), (-.065, .8, .02, .04), (-.11, .68, .02, .03), (.15, .68, -.03, .03), (.2, .57, .0, .03)],
        "prop": [(-.21, .42, .1, .04), (-.24, .25, .14, .04), (-.28, .05, .2, .04), (.23, .6, .1, .05), (.25, .5, .1, .05), (.25, .68, .1, .04), (.22, .48, .1, .03)], "colour": 1.5,
        "cut": lambda p, c: (p[:, 0] < -.13) & (p[:, 1] < .497) & (p[:, 2] > .06) | (p[:, 0] > .125) & (p[:, 1] > .42) & (p[:, 1] < .722) & (p[:, 2] > np.interp(p[:, 0], [.12, .16, .19, .215, .235, .245, .27, .3], [.1, .095, .058, .05, .02, -.035, -.065, -.1])) | (p[:, 0] > .165) & (p[:, 1] > .42) & (p[:, 1] < .514) & (p[:, 2] > .012),
        "pin": [(lambda p: (p[:, 2] < -.085) & (np.abs(p[:, 0]) > .03) & (p[:, 1] > .72) & (np.abs(p[:, 0]) < .3), "UpperChest", "white")],
        "cloth": (.60, .055), "hair_loose": 1.0},
    "swordf": {
        "sex": "f", "j": {
            "Hips": (-.112, .585, -.07), "Spine": (-.115, .63, -.07), "Chest": (-.115, .685, -.08), "UpperChest": (-.115, .75, -.09), "Neck": (-.115, .825, -.1), "Head": (-.118, .865, -.085),
            "L_Shoulder": (-.09, .81, -.1), "L_UpperArm": (-.022, .795, -.105), "L_LowerArm": (.05, .655, -.105), "L_Hand": (.092, .51, -.085), "L_Tip": (.095, .455, -.065),
            "R_Shoulder": (-.14, .81, -.1), "R_UpperArm": (-.208, .795, -.115), "R_LowerArm": (-.262, .655, -.12), "R_Hand": (-.3, .51, -.1), "R_Tip": (-.302, .455, -.085),
            "L_UpperLeg": (-.055, .53, -.07), "L_LowerLeg": (-.016, .31, -.088), "L_Foot": (.012, .085, -.12), "L_ToeBase": (.025, .025, -.06),
            "R_UpperLeg": (-.17, .53, -.07), "R_LowerLeg": (-.214, .31, -.088), "R_Foot": (-.25, .085, -.12), "R_ToeBase": (-.262, .025, -.06)},
        "head": [(-.12, .92, -.05, .07), (-.12, .96, -.1, .05), (-.12, .85, -.19, .05), (-.12, .75, -.205, .05), (-.16, .7, -.19, .03), (-.07, .7, -.19, .03), (-.165, .83, -.05, .018), (-.07, .83, -.05, .018), (-.18, .77, -.03, .015), (-.065, .77, -.02, .012)],
        "body": [(-.115, .76, -.03, .03), (-.115, .68, -.03, .05), (-.115, .8, -.05, .018), (-.22, .8, -.11, .045), (0, .82, -.1, .06), (.05, .79, -.1, .06), (.08, .75, -.1, .04), (-.26, .65, -.12, .05), (.05, .65, -.1, .05), (-.115, .6, -.08, .09)], "prop": [], "colour": 1.5,
        "cut": lambda p, c: blade(p, (.008, .58, -.19), (.34, .172, .205), (.125, .026), (.185, .07)),
        "cloth": (.52, .052), "hair_loose": .6},
    "protector": {
        "sex": "m", "j": {
            "Hips": (.092, .615, .07), "Spine": (.094, .66, .07), "Chest": (.095, .71, .068), "UpperChest": (.095, .77, .055), "Neck": (.095, .845, .04), "Head": (.096, .88, .055),
            "L_Shoulder": (.12, .825, .045), "L_UpperArm": (.185, .80, .055), "L_LowerArm": (.25, .685, .065), "L_Hand": (.268, .585, .115), "L_Tip": (.255, .53, .137),
            "R_Shoulder": (.07, .825, .045), "R_UpperArm": (.005, .80, .045), "R_LowerArm": (-.055, .755, .04), "R_Hand": (-.12, .795, .14), "R_Tip": (-.155, .825, .195),
            "L_UpperLeg": (.14, .575, .07), "L_LowerLeg": (.195, .37, .15), "L_Foot": (.25, .10, .12), "L_ToeBase": (.275, .03, .19),
            "R_UpperLeg": (.045, .575, .065), "R_LowerLeg": (-.015, .37, .045), "R_Foot": (-.045, .10, -.015), "R_ToeBase": (-.085, .03, .04)},
        "head": [(.097, .93, .06, .07)], "body": [(.095, .78, .1, .06), (.095, .8, -.01, .04), (.0, .8, .04, .05), (.2, .82, .05, .07), (.25, .68, .07, .05), (-.06, .755, .05, .03), (.095, .68, .06, .08)], "prop": [],
        "cut": lambda p, c: (p[:, 2] > .135) & ((p[:, 1] < .775) | (p[:, 1] > .862)) & (np.abs(p[:, 0] - (-.17 + (1 - p[:, 1]) * .105)) < np.where(p[:, 1] > .68, .125, .07)) & ~((p[:, 2] < .178) & (p[:, 0] > -.05)),
        "cloth": (.615, .06), "hair_loose": 0.0, "lift": 1.45},
    "wraith": {
        "sex": "m", "j": {
            "Hips": (-.055, .555, -.005), "Spine": (-.058, .60, .0), "Chest": (-.06, .66, .01), "UpperChest": (-.06, .73, .0), "Neck": (-.057, .82, .015), "Head": (-.055, .86, .04),
            "L_Shoulder": (-.03, .80, -.01), "L_UpperArm": (.03, .775, -.02), "L_LowerArm": (.095, .61, -.035), "L_Hand": (.138, .65, .005), "L_Tip": (.155, .685, .03),
            "R_Shoulder": (-.085, .80, .005), "R_UpperArm": (-.165, .775, .015), "R_LowerArm": (-.235, .665, .09), "R_Hand": (-.125, .69, .175), "R_Tip": (-.08, .70, .185),
            "L_UpperLeg": (-.0, .51, -.02), "L_LowerLeg": (.065, .27, -.05), "L_Foot": (.095, .075, -.115), "L_ToeBase": (.15, .025, -.07),
            "R_UpperLeg": (-.11, .51, .0), "R_LowerLeg": (-.2, .27, .03), "R_Foot": (-.262, .075, .015), "R_ToeBase": (-.265, .025, .08)},
        "head": [(-.055, .93, .08, .08), (-.055, .95, .0, .06)], "body": [(-.06, .74, .06, .07), (-.06, .78, -.09, .07), (.02, .78, -.03, .06), (-.18, .78, .0, .06), (-.06, .62, .0, .1), (-.24, .67, .09, .05), (.1, .61, -.04, .05)], "prop": [],
        "cut": lambda p, c: (seg_dist(p, np.array((-.22, .94, .12)), np.array((-.105, .735, .165)))[0] < .034) & (p[:, 2] > .098) | (seg_dist(p, np.array((-.075, .68, .2)), np.array((.04, .47, .262)))[0] < .03) & (p[:, 1] < .675),
        "pin": [(lambda p: seg_dist(p, np.array((-.165, .56, .05)), np.array((-.285, .33, -.26)))[0] < .024, "Hips", "")],
        "ribbon": lambda p: np.clip(seg_dist(p, np.array((.05, .60, -.13)), np.array((.27, .28, -.2)))[1] * 1.1, 0, 1) * (seg_dist(p, np.array((.0, .68, -.15)), np.array((.27, .22, -.2)))[0] < .12) * (p[:, 2] < -.095) * (p[:, 0] > .02) * (p[:, 1] < .60),
        "cloth": (.54, .058), "hair_loose": 0.0, "lift": 1.25},
    "nun": {
        "sex": "f", "j": {
            "Hips": (0, .60, .055), "Spine": (.008, .645, .075), "Chest": (.01, .69, .07), "UpperChest": (.005, .745, .055), "Neck": (0, .82, .045), "Head": (0, .865, .055),
            "L_Shoulder": (.025, .805, .045), "L_UpperArm": (.085, .79, .045), "L_LowerArm": (.116, .665, .025), "L_Hand": (.155, .54, .075), "L_Tip": (.165, .485, .1),
            "R_Shoulder": (-.025, .805, .045), "R_UpperArm": (-.085, .79, .045), "R_LowerArm": (-.125, .66, .035), "R_Hand": (-.18, .54, .05), "R_Tip": (-.2, .485, .08),
            "L_UpperLeg": (.065, .565, .06), "L_LowerLeg": (.085, .32, .055), "L_Foot": (.138, .095, .005), "L_ToeBase": (.145, .025, .045),
            "R_UpperLeg": (-.065, .565, .075), "R_LowerLeg": (-.08, .32, .12), "R_Foot": (-.153, .095, .09), "R_ToeBase": (-.158, .025, .135)},
        "head": [(0, .92, .07, .06), (0, .96, .0, .06), (0, .85, -.06, .06), (-.14, .82, -.03, .05), (.14, .82, -.03, .05), (-.2, .72, -.05, .06), (.2, .72, -.05, .06), (-.22, .62, -.08, .05), (.22, .62, -.08, .05), (0, .65, -.1, .05), (-.07, .52, -.13, .05), (.07, .52, -.13, .05), (-.06, .83, .05, .018), (.05, .83, .05, .018)],
        "body": [(.005, .75, .14, .05), (0, .81, .07, .015), (.085, .78, .05, .025), (-.085, .78, .05, .025), (0, .67, .08, .06), (.12, .65, .03, .035), (-.13, .65, .04, .035), (-.17, .58, .05, .04), (.16, .58, .06, .04), (0, .55, -.02, .03), (0, .3, -.06, .05)], "colour": 2.0,
        "prop": [(-.255, .42, .08, .03), (.2, .43, .11, .025)], "cut": lambda p, c: ((p[:, 0] < -.175) | (p[:, 0] > .168) | (p[:, 0] > .15) & (p[:, 2] > .085)) & (p[:, 1] < .482) & (p[:, 1] > .38) & (p[:, 2] > .055) | (np.abs(p[:, 0]) > .135) & (p[:, 1] < .54) & (p[:, 1] > .38) & (p[:, 2] > .05) & (c[:, 3] > .45),
        "not_arm": lambda p: (p[:, 1] < .60) & (np.abs(p[:, 0]) < np.where(p[:, 2] < .0, .2, .135)),
        "cloth": (.60, .05), "hair_loose": 1.0, "tabard": (-.002, .04, .11)},
    "lancer": {
        "sex": "m", "j": {
            "Hips": (-.012, .59, .055), "Spine": (-.01, .635, .055), "Chest": (-.005, .69, .055), "UpperChest": (.003, .755, .05), "Neck": (.008, .84, .03), "Head": (.01, .875, .045),
            "L_Shoulder": (.035, .82, .03), "L_UpperArm": (.095, .80, .02), "L_LowerArm": (.145, .67, .02), "L_Hand": (.21, .565, .09), "L_Tip": (.262, .505, .11),
            "R_Shoulder": (-.02, .82, .03), "R_UpperArm": (-.075, .80, .02), "R_LowerArm": (-.122, .69, .012), "R_Hand": (-.195, .635, .09), "R_Tip": (-.238, .61, .12),
            "L_UpperLeg": (.045, .555, .06), "L_LowerLeg": (.08, .32, .075), "L_Foot": (.125, .085, .055), "L_ToeBase": (.14, .025, .12),
            "R_UpperLeg": (-.065, .555, .05), "R_LowerLeg": (-.083, .32, .035), "R_Foot": (-.102, .085, .01), "R_ToeBase": (-.115, .025, .07)},
        "head": [(.01, .93, .05, .07), (.01, .97, .04, .05)], "body": [(0, .77, .08, .06), (0, .8, -.03, .05), (.01, .845, -.02, .03), (.06, .86, .05, .03), (-.045, .86, .05, .03), (.12, .8, .02, .05), (-.1, .8, .02, .05), (0, .7, .06, .08)], "prop": [],
        "cut": lambda p, c: blade(p, (-.283, .99, .15), (-.15, .03, .086), (.345, .085), (.372, .024)) & (p[:, 0] < -.14) & (p[:, 1] > .05) | blade(p, (-.15, .03, .086), (-.283, .99, .15), (.03, .03), (9, 0)) & (p[:, 1] > .045),
        "not_arm": lambda p: (p[:, 2] < -.04) & (p[:, 1] < .80), "cloth": (.59, .058), "hair_loose": 0.0},
    "white": {
        "sex": "m", "j": {
            "Hips": (0, .595, .045), "Spine": (0, .64, .045), "Chest": (0, .695, .045), "UpperChest": (0, .76, .035), "Neck": (-.004, .85, .03), "Head": (-.008, .885, .035),
            "L_Shoulder": (.025, .835, .02), "L_UpperArm": (.088, .82, .018), "L_LowerArm": (.137, .69, .005), "L_Hand": (.166, .56, .045), "L_Tip": (.17, .495, .06),
            "R_Shoulder": (-.025, .835, .02), "R_UpperArm": (-.092, .82, .018), "R_LowerArm": (-.155, .685, .01), "R_Hand": (-.197, .56, .028), "R_Tip": (-.208, .495, .045),
            "L_UpperLeg": (.045, .565, .045), "L_LowerLeg": (.045, .345, .025), "L_Foot": (.052, .085, -.02), "L_ToeBase": (.058, .025, .035),
            "R_UpperLeg": (-.045, .565, .05), "R_LowerLeg": (-.085, .345, .09), "R_Foot": (-.145, .085, .075), "R_ToeBase": (-.165, .025, .15)},
        "head": [(-.01, .935, .04, .065), (0, .965, .03, .05)], "body": [(0, .76, .09, .05), (0, .78, -.02, .05), (-.01, .83, .07, .025), (.05, .87, .03, .025), (-.055, .87, .03, .025), (.1, .82, .02, .05), (-.1, .82, .02, .05)], "prop": [], "colour": 1.0,
        "cut": lambda p, c: blade(p, (-.113, .628, -.088), (-.217, .475, .045), (.13, .026), (.215, .036)) & (p[:, 1] > .43) | blade(p, (-.217, .475, .045), (-.30, .31, .158), (-9, 0), (0, .03)) & (p[:, 1] > .30) & (p[:, 1] < .48)
            | blade(p, (-.30, .31, .158), (-.385, .06, .275), (-9, 0), (-.02, .035)) | (p[:, 2] < -.05) & (p[:, 1] > .49) & (p[:, 1] < .65) & (p[:, 0] < -.085),
        "not_arm": lambda p: (p[:, 1] < .60) & (np.abs(p[:, 0]) < .135), "cloth": (.59, .056), "tabard": (-.065, .02, .11), "hair_loose": 0.0, "tone": (.82, .76, .70)},
    "bard": {
        "sex": "m", "j": {
            "Hips": (.015, .58, .05), "Spine": (.018, .625, .055), "Chest": (.02, .68, .055), "UpperChest": (.02, .745, .045), "Neck": (.014, .83, .03), "Head": (.01, .865, .045),
            "L_Shoulder": (.045, .81, .025), "L_UpperArm": (.105, .79, .015), "L_LowerArm": (.175, .655, .02), "L_Hand": (.143, .615, .11), "L_Tip": (.095, .60, .148),
            "R_Shoulder": (-.015, .81, .03), "R_UpperArm": (-.072, .79, .04), "R_LowerArm": (-.148, .655, .055), "R_Hand": (-.205, .55, .125), "R_Tip": (-.24, .485, .14),
            "L_UpperLeg": (.06, .545, .045), "L_LowerLeg": (.055, .33, .035), "L_Foot": (.045, .085, .0), "L_ToeBase": (.08, .025, .045),
            "R_UpperLeg": (-.035, .545, .06), "R_LowerLeg": (-.08, .33, .095), "R_Foot": (-.128, .085, .10), "R_ToeBase": (-.148, .025, .165)},
        "head": [(.01, .90, .06, .05), (.01, .955, .04, .09), (-.1, .95, .0, .09), (-.03, .84, -.03, .025), (-.085, .82, -.02, .02)], "body": [(.02, .75, .1, .06), (.02, .76, -.04, .04), (.05, .82, .05, .025), (-.03, .82, .05, .025), (-.1, .76, .04, .05), (.13, .74, .02, .05), (.02, .68, .05, .08)],
        "prop": [(.07, .73, -.17, .06), (.165, .92, -.13, .04)], "colour": 1.2,
        "cut": lambda p, c: (p[:, 2] < -.072) & (p[:, 1] > .60) & (p[:, 0] > -.07) | blade(p, (.19, .94, -.14), (.09, .78, -.085), (-9, 0), (0, .038)) & (p[:, 2] < -.06) & (p[:, 1] > .74)
            | (np.linalg.norm(p - np.array((.11, .54, .115)), axis=1) < .06) & (p[:, 1] < .568) & (p[:, 2] > .085) | (seg_dist(p, np.array((.095, .62, .145)), np.array((.178, .21, -.05)))[0] < .02) & (p[:, 1] < .56),
        "not_arm": lambda p: (p[:, 1] < .60) & (p[:, 0] > -.17) & (p[:, 0] < .09) | (p[:, 2] < -.045) & (p[:, 1] < .7), "cloth": (.57, .056), "tabard": (-.03, .05, .11), "hair_loose": .5},
    "demon": {
        "sex": "m", "j": {
            "Hips": (0, .585, .06), "Spine": (0, .63, .062), "Chest": (0, .685, .062), "UpperChest": (0, .75, .055), "Neck": (-.004, .83, .035), "Head": (-.008, .865, .045),
            "L_Shoulder": (.03, .81, .025), "L_UpperArm": (.09, .79, .025), "L_LowerArm": (.13, .655, .055), "L_Hand": (.158, .55, .125), "L_Tip": (.18, .49, .16),
            "R_Shoulder": (-.03, .81, .025), "R_UpperArm": (-.09, .79, .025), "R_LowerArm": (-.195, .665, .045), "R_Hand": (-.275, .575, .112), "R_Tip": (-.308, .545, .13),
            "L_UpperLeg": (.052, .555, .06), "L_LowerLeg": (.072, .33, .02), "L_Foot": (.095, .08, -.03), "L_ToeBase": (.115, .025, .03),
            "R_UpperLeg": (-.052, .555, .06), "R_LowerLeg": (-.09, .33, .09), "R_Foot": (-.135, .08, .08), "R_ToeBase": (-.152, .025, .145)},
        "head": [(-.01, .90, .05, .05), (0, .94, .03, .06), (-.075, .95, .01, .05), (.06, .95, .01, .05)], "body": [(0, .76, .1, .05), (0, .76, -.02, .05), (.1, .79, .02, .06), (-.1, .79, .02, .06), (.055, .85, .03, .02), (-.06, .85, .03, .02), (0, .8, -.06, .05)], "prop": [],
        "cut": lambda p, c: (p[:, 2] > .095) & ~((p[:, 0] > -.19) & (p[:, 1] < .07)) & ((p[:, 1] > .592) & (p[:, 0] < -.285) | (p[:, 1] < .533) & (p[:, 1] > .43) & (np.abs(p[:, 0] + .285) < .11) & (p[:, 2] > .105) | blade(p, (-.31, .635, .13), (-.205, .005, .143), (-9, 0), (.10, .055))),
        "not_arm": lambda p: (p[:, 2] < -.02) | (p[:, 1] < .62) & (np.abs(p[:, 0]) < .12) | (p[:, 1] < .484) | (p[:, 1] < .61) & (p[:, 2] < .06), "cloth": (.60, .056), "tabard": (.0, .05, .11), "hair_loose": .6, "lift": 1.25, "tone": (.88, .83, .78)},
    "light": {
        "sex": "m", "j": {
            "Hips": (0, .555, .10), "Spine": (0, .60, .10), "Chest": (0, .66, .10), "UpperChest": (0, .725, .095), "Neck": (0, .82, .09), "Head": (0, .855, .105),
            "L_Shoulder": (.03, .795, .09), "L_UpperArm": (.095, .78, .095), "L_LowerArm": (.225, .76, .11), "L_Hand": (.35, .75, .15), "L_Tip": (.43, .745, .18),
            "R_Shoulder": (-.03, .795, .09), "R_UpperArm": (-.095, .78, .095), "R_LowerArm": (-.225, .76, .11), "R_Hand": (-.35, .75, .15), "R_Tip": (-.43, .745, .18),
            "L_UpperLeg": (.065, .52, .10), "L_LowerLeg": (.105, .29, .11), "L_Foot": (.148, .065, .085), "L_ToeBase": (.165, .025, .16),
            "R_UpperLeg": (-.065, .52, .10), "R_LowerLeg": (-.105, .29, .11), "R_Foot": (-.148, .065, .085), "R_ToeBase": (-.165, .025, .16)},
        "head": [(0, .89, .13, .05), (0, .93, .08, .06), (0, .995, .10, .12)], "body": [(0, .74, .16, .05), (0, .75, .0, .05), (.1, .8, .08, .05), (-.1, .8, .08, .05), (0, .62, .1, .1)], "prop": [],
        "not_arm": lambda p: (p[:, 1] < .585) | (np.abs(p[:, 0]) < .15) | (p[:, 2] < .045) & (p[:, 1] < .72), "cloth": (.56, .0), "feet": .068, "hair_loose": 0.0, "blue": True, "lift": .88},
    "ronin": {
        "sex": "m", "j": {
            "Hips": (.015, .585, .04), "Spine": (.015, .63, .045), "Chest": (.015, .685, .045), "UpperChest": (.015, .75, .035), "Neck": (.012, .845, .02), "Head": (.01, .878, .035),
            "L_Shoulder": (.045, .825, .01), "L_UpperArm": (.115, .80, .0), "L_LowerArm": (.185, .655, .03), "L_Hand": (.145, .645, .11), "L_Tip": (.085, .615, .155),
            "R_Shoulder": (-.02, .825, .015), "R_UpperArm": (-.09, .80, .02), "R_LowerArm": (-.15, .65, .035), "R_Hand": (-.175, .53, .07), "R_Tip": (-.17, .46, .092),
            "L_UpperLeg": (.07, .55, .04), "L_LowerLeg": (.085, .31, .01), "L_Foot": (.09, .07, -.035), "L_ToeBase": (.125, .02, .03),
            "R_UpperLeg": (-.045, .55, .045), "R_LowerLeg": (-.095, .31, .05), "R_Foot": (-.145, .07, .03), "R_ToeBase": (-.155, .02, .11)},
        "head": [(.01, .91, .05, .05), (.01, .95, .03, .05), (-.05, .96, -.06, .05), (-.09, .91, -.08, .05)], "body": [(.015, .77, .07, .05), (.015, .78, -.03, .05), (.1, .78, .0, .05), (-.08, .78, .02, .05), (.01, .84, -.01, .025), (.01, .83, .05, .02)], "prop": [],
        "cut": lambda p, c: blade(p, (.038, .705, .19), (.095, .60, .14), (.07, .024), (9, 0)),
        "pin": [(lambda p: (seg_dist(p, np.array((.105, .575, .12)), np.array((.225, .23, -.032)))[0] < .024) & (p[:, 1] < .59), "Hips", "")],
        "not_arm": lambda p: (p[:, 1] < .60) & (p[:, 0] > -.115) & (p[:, 0] < .15) | (p[:, 2] < -.05) & (np.abs(p[:, 0]) < .12), "cloth": (.58, .0), "feet": .06, "sleeve": .85, "hair_loose": .6},
}
PARENT = {"Spine": "Hips", "Chest": "Spine", "UpperChest": "Chest", "Neck": "UpperChest", "Head": "Neck"}
for s in "LR":
    PARENT.update({s + "_Shoulder": "UpperChest", s + "_UpperArm": s + "_Shoulder", s + "_LowerArm": s + "_UpperArm", s + "_Hand": s + "_LowerArm",
                   s + "_UpperLeg": "Hips", s + "_LowerLeg": s + "_UpperLeg", s + "_Foot": s + "_LowerLeg", s + "_ToeBase": s + "_Foot"})
NEXT = {"Hips": "Spine", "Spine": "Chest", "Chest": "UpperChest", "UpperChest": "Neck", "Neck": "Head"}
for s in "LR":
    NEXT.update({s + "_Shoulder": s + "_UpperArm", s + "_UpperArm": s + "_LowerArm", s + "_LowerArm": s + "_Hand", s + "_Hand": s + "_Tip",
                 s + "_UpperLeg": s + "_LowerLeg", s + "_LowerLeg": s + "_Foot", s + "_Foot": s + "_ToeBase"})
# girth of the seeds around each bone (share of the height)
GIRTH = {"Hips": .075, "Spine": .07, "Chest": .075, "UpperChest": .08, "Neck": .03, "Shoulder": .035, "UpperArm": .045, "LowerArm": .038, "Hand": .035, "UpperLeg": .05, "LowerLeg": .045, "Foot": .04, "ToeBase": .04}


def lab(rgb):
    c = np.where(rgb > .04045, ((rgb + .055) / 1.055) ** 2.4, rgb / 12.92)
    x = c @ np.array([[.4124, .2126, .0193], [.3576, .7152, .1192], [.1805, .0722, .9505]]) / np.array([.9505, 1, 1.089])
    f = np.where(x > .008856, np.cbrt(x), 7.787 * x + 16 / 116)
    return np.stack([116 * f[:, 1] - 16, 500 * (f[:, 0] - f[:, 1]), 200 * (f[:, 1] - f[:, 2])], 1)


def seg_dist(p, a, b):
    d = b - a
    t = np.clip((p - a) @ d / max(d @ d, 1e-9), 0, 1)
    return np.linalg.norm(p - a - t[:, None] * d, axis=1), t


def spread(n, e, cost, seeds):
    """Label every vertex with the seed group that is nearest along the surface. seeds = list of index arrays."""
    from scipy.sparse import coo_matrix
    from scipy.sparse.csgraph import dijkstra
    i, j, c = [e[:, 0], e[:, 1]], [e[:, 1], e[:, 0]], [cost, cost]
    for k, s in enumerate(seeds):
        i += [np.full(len(s), n + k)]; j += [s]; c += [np.full(len(s), 1e-6)]
    m = coo_matrix((np.concatenate(c), (np.concatenate(i), np.concatenate(j))), shape=(n + len(seeds),) * 2).tocsr()
    d = dijkstra(m, directed=True, indices=[n + k for k in range(len(seeds))])[:, :n]
    return np.where(np.isfinite(d.min(0)), d.argmin(0), -1), d


def align(a, b):
    """Smallest rotation from direction a to b."""
    a, b = np.array(a, float), np.array(b, float) / np.linalg.norm(b)
    v, c = np.cross(a, b), a @ b
    k = np.array([[0, -v[2], v[1]], [v[2], 0, -v[0]], [-v[1], v[0], 0]])
    return np.eye(3) + k + k @ k / (1 + c)


def patch(v, uv, col, W, inv, q, f, fp):
    """Close the holes that the removed head and props leave in the costume: rings from the rim to its middle, in one
    plain colour of the rim. Only the holes that are left by props."""
    from collections import defaultdict
    b = q[fp == 0]; cnt = defaultdict(int); src = {}
    for t, o in zip(b, f[fp == 0]):
        for a, c in ((0, 1), (1, 2), (2, 0)):
            cnt[(min(t[a], t[c]), max(t[a], t[c]))] += 1; src[(t[a], t[c])] = (o[a], o[c])
    nxt = defaultdict(list)
    for (a, c), o in src.items():
        if cnt[(min(a, c), max(a, c))] == 1: nxt[c].append((a, o[1]))       # reversed: the patch faces the same way
    cut = set(q[fp != 0].ravel())
    nv, nn, nu, nw, nf, nl, ns = [], [], [], [], [], [], []
    headv = set(q[fp == 1].ravel())
    while nxt:
        s0 = next(iter(nxt)); loop = []; cur = s0
        while nxt.get(cur):
            a, o = nxt[cur].pop()
            if not nxt[cur]: del nxt[cur]
            loop.append((cur, o)); cur = a
            if cur == s0: break
        if len(loop) < 5 or sum(x[0] in cut for x in loop) < len(loop) * .6: continue
        ids = np.array([x[1] for x in loop]); P = v[ids]
        lab_ = 0
        if sum(x[0] in headv for x in loop) > len(loop) * .5: continue
        C = np.median(col[ids], 0); best = ids[np.linalg.norm(col[ids] - C, axis=1).argmin()]
        base = len(v) + sum(len(x) for x in nv); m = len(ids); rings = 6
        R, Wt = [P], [W[ids]]
        for _ in range(1, rings):
            x, w = R[-1], Wt[-1]
            for _ in range(5): x = .5 * x + .25 * (np.roll(x, 1, 0) + np.roll(x, -1, 0)); w = .5 * w + .25 * (np.roll(w, 1, 0) + np.roll(w, -1, 0))
            k = 1. / (rings - len(R) + 1)
            mid = x.mean(0); R.append(x + (mid - x) * k); Wt.append(w + (w.mean(0) - w) * k)
        R.append(R[-1].mean(0, keepdims=True)); Wt.append(Wt[-1].mean(0, keepdims=True))
        X = np.vstack(R); nv.append(X); nw.append(np.vstack(Wt)); nu.append(np.repeat(uv[best][None], len(X), 0)); ns.append(np.zeros(len(X)))
        T = []
        for r_ in range(rings - 1):
            for i in range(m):
                a, c = r_ * m + i, r_ * m + (i + 1) % m
                T += [(a, c, c + m), (a, c + m, a + m)]
        e0 = (rings - 1) * m; T += [(e0 + i, e0 + (i + 1) % m, e0 + m) for i in range(m)]
        T = np.array(T)
        g = np.cross(X[T[:, 1]] - X[T[:, 0]], X[T[:, 2]] - X[T[:, 0]]); N = np.zeros_like(X)
        for j in range(3): np.add.at(N, T[:, j], g)
        nn.append(N / np.maximum(np.linalg.norm(N, axis=1, keepdims=True), 1e-12)); nf.append(T + base); nl.append(np.full(len(T), lab_))
    if not nv: return f, fp, None
    return np.vstack([f] + nf), np.concatenate([fp] + nl), {"v": np.vstack(nv), "n": np.vstack(nn), "uv": np.vstack(nu), "w": np.vstack(nw), "skin": np.concatenate(ns)}


def skin_mask(c):
    L, a, b = c.T
    return np.clip((L - 52) / 10, 0, 1) * np.clip((a - 1) / 4, 0, 1) * np.clip((24 - a) / 4, 0, 1) * np.clip((b - 3) / 4, 0, 1) * np.clip((34 - b) / 6, 0, 1)


def match_skin(tex, uv, v, f, fp, head, name, tone=(1, 1, 1)):
    """One skin colour for the whole figure: the face gets the colour of the chest, arms and legs."""
    from PIL import Image, ImageDraw, ImageFilter
    lin = lambda c: np.where(c > .04045, ((c + .055) / 1.055) ** 2.4, c / 12.92)
    size = tex.size
    isl = Image.new("L", size, 0); dr = ImageDraw.Draw(isl)
    P = np.column_stack([uv[:, 0] * size[0], (1 - uv[:, 1]) * size[1]])
    face = np.linalg.norm(v[f].mean(1) - (head + np.array([0, .04, .045])), axis=1) < .068      # blond hair must not count
    for k in (1, 2):                                  # 1 = costume, 2 = face
        for t in f[(fp == k - 1) & (face | (k == 1))]: dr.polygon([tuple(x) for x in P[t]], fill=k)
    px = np.asarray(tex, float) / 255; il = np.asarray(isl)
    sm = np.zeros(il.shape)
    for k in (1, 2): sm[il == k] = skin_mask(lab(px[il == k]))
    med = []
    for k in (1, 2):
        w = (il == k) & (sm > .8); med.append((int(w.sum()), np.median(lin(px[w]), 0) if w.sum() > 500 else None))
    if med[0][1] is None or med[1][1] is None: return tex
    k = np.clip(med[0][1] / med[1][1], .72, 1.3)
    soft = np.asarray(Image.fromarray(((il == 2) * sm * 255).astype("u1")).filter(ImageFilter.GaussianBlur(size[0] / 900)), float)[..., None] / 255
    out = lin(px) * (1 + (k - 1) * np.maximum(soft, ((il == 2) * sm)[..., None]))
    out *= 1 + (np.array(tone) - 1) * ((il > 0) * sm)[..., None]            # skin that is too pale for the light of the game
    out = np.clip(np.where(out > .0031308, 1.055 * np.maximum(out, 1e-9) ** (1 / 2.4) - .055, out * 12.92), 0, 1)
    print(name, "face skin x", k.round(2))
    return Image.fromarray((out * 255).round().astype("u1"))


def build(name, folder, out):
    import trimesh
    from PIL import Image
    cfg = CFG[name]
    m = list(trimesh.load(f"{folder}/{name}_d.glb", process=False).geometry.values())[0]
    v, f, uv = np.array(m.vertices), np.array(m.faces), np.array(m.visual.uv)
    nrm = np.array(m.vertex_normals)
    tex = m.visual.material.baseColorTexture.convert("RGB")
    px = np.asarray(tex, float) / 255
    h, w = px.shape[:2]
    col = lab(px[np.clip(((1 - uv[:, 1]) * h).astype(int) % h, 0, h - 1), np.clip((uv[:, 0] * w).astype(int) % w, 0, w - 1)])
    orm = np.asarray(m.visual.material.metallicRoughnessTexture.convert("RGB").resize((w, h)), float) / 255
    met = orm[np.clip(((1 - uv[:, 1]) * h).astype(int) % h, 0, h - 1), np.clip((uv[:, 0] * w).astype(int) % w, 0, w - 1), 2]
    # welded copy for everything that follows the surface
    _, first, inv = np.unique(np.round(v * 20000).astype(int), axis=0, return_index=True, return_inverse=True)
    inv = inv.ravel(); p = v[first]; n = len(p); q = inv[f]
    cc = np.zeros((n, 3)); np.add.at(cc, inv, col); cc /= np.bincount(inv, minlength=n)[:, None]
    mm = np.bincount(inv, met, n) / np.bincount(inv, minlength=n)
    e = np.unique(np.sort(np.vstack([q[:, [0, 1]], q[:, [1, 2]], q[:, [2, 0]]]), 1), axis=0); e = e[e[:, 0] != e[:, 1]]
    ln = np.linalg.norm(p[e[:, 0]] - p[e[:, 1]], axis=1) + 1e-6
    dc = np.linalg.norm(cc[e[:, 0]] - cc[e[:, 1]], axis=1)
    J = {k: np.array(x, float) for k, x in cfg["j"].items()}

    # ---- parts: 0 costume, 1 head, 2 prop
    ball = lambda l: np.unique(np.concatenate([np.where(np.linalg.norm(p - np.array(b[:3]), axis=1) < b[3])[0] for b in l])) if l else np.array([], int)
    hs, bs, ps = ball(cfg["head"]), ball(cfg["body"]), ball(cfg["prop"])
    bs = np.union1d(bs, np.where((p[:, 1] < J["Hips"][1] - .09) & (np.abs(p[:, 0]) < .2) & (p[:, 2] > -.0))[0])
    bs = np.union1d(bs, np.where(np.minimum.reduce([seg_dist(p, J[s + "_" + a], J[s + "_" + b])[0] for s in "LR" for a, b in (("UpperLeg", "LowerLeg"), ("LowerLeg", "Foot"))]) < .05)[0])
    bs = np.setdiff1d(np.setdiff1d(bs, hs), ps); hs = np.setdiff1d(hs, ps)
    part, _ = spread(n, e, ln * (1 + dc * cfg.get("colour", .6)), [bs, hs, ps])
    part[part < 0] = 0
    if "cut" in cfg: part[cfg["cut"](p, np.column_stack([cc, mm])) & (part != 1)] = 2

    # even out the border between the parts
    from scipy.sparse import coo_matrix as _coo
    ad = _coo((np.ones(len(e) * 2), (np.r_[e[:, 0], e[:, 1]], np.r_[e[:, 1], e[:, 0]])), shape=(n, n)).tocsr()
    for _ in range(6):
        vote = np.stack([ad @ (part == k).astype(float) for k in range(3)], 1); vote[np.arange(n), part] += 1.5
        part = vote.argmax(1)

    # scraps of the props that are left hanging in the air
    from scipy.sparse.csgraph import connected_components
    o = (part[e[:, 0]] == 0) & (part[e[:, 1]] == 0)
    _, comp = connected_components(_coo((np.ones(o.sum()), (e[o, 0], e[o, 1])), shape=(n, n)), directed=False)
    size = np.bincount(comp); by = np.zeros(len(size), bool)
    x = part[e[:, 0]] != part[e[:, 1]]
    for a_, b_ in ((0, 1), (1, 0)): by[comp[e[x][part[e[x, a_]] == 2][:, b_]]] = True
    part[(part == 0) & by[comp] & (size[comp] < 450)] = 2

    # ---- skin weights
    names = [b for b in list(NEXT) if b != "Head"] + ["L_ToeBase", "R_ToeBase"]
    dist = []
    for b in names:
        a = J[b]; z = J[NEXT[b]] if b in NEXT else a + np.array([0, -.005, .03])
        dist.append(seg_dist(p, a, z)[0] / (GIRTH[b.split("_")[-1]] * (cfg.get("torso", 1) if b in ("Spine", "Chest", "UpperChest") else 1)))
    dist = np.array(dist)
    if "not_arm" in cfg:                             # a skirt that touches the sleeves
        no = cfg["not_arm"](p); ar = [i for i, x in enumerate(names) if any(k in x for k in ("Arm", "Hand", "Shoulder"))]
        dist[np.ix_(ar, np.where(no)[0])] = 9
    near = dist.argmin(0); ok = dist.min(0) < 1.0
    seeds = [np.where((near == k) & ok & (part == 0))[0] for k in range(len(names))]
    keep = part[e[:, 0]] == part[e[:, 1]]
    lb, dall = spread(n, e[keep], ln[keep], seeds)
    lb[lb < 0] = near[lb < 0]
    if "not_arm" in cfg:                             # cape and skirt: nearest bone of the body instead
        dd = dall.copy(); dd[ar] = np.inf; fix = no & np.isin(lb, ar) & np.isfinite(dd.min(0)); lb[fix] = dd.argmin(0)[fix]
    W = np.zeros((n, len(names) + 1)); W[np.arange(n), lb] = 1
    H = len(names)
    W[part == 1] = 0; W[part == 1, H] = 1
    # cloth below the hips: follows the hips and, more towards the hem, the legs
    yc, rl = cfg["cloth"]
    leg = np.minimum.reduce([seg_dist(p, J[s + "_" + a], J[s + "_" + b])[0] for s in "LR" for a, b in (("UpperLeg", "LowerLeg"), ("LowerLeg", "Foot"), ("Foot", "ToeBase"))])
    armb = np.array([any(x in nm for x in ("Arm", "Hand", "Shoulder")) for nm in names] + [False])
    loose = np.clip((yc - p[:, 1]) / .06, 0, 1) * (1 if rl <= 0 else np.clip((leg - rl) / .02, 0, 1)) * (part == 0) * (~armb[lb])
    if "tabard" in cfg:      # narrow cloth between the legs, in front
        tx, tw_, tz = cfg["tabard"]
        loose = np.maximum(loose, np.clip((yc - .02 - p[:, 1]) / .04, 0, 1) * (np.abs(p[:, 0] - tx) < tw_) * (p[:, 2] > tz) * (part == 0))
    if rl <= 0: loose *= np.clip((p[:, 1] - .012) / .01, 0, 1)
    if "feet" in cfg: loose *= ~((p[:, 1] < cfg["feet"]) & (leg < .075))       # shoes below a closed robe
    drop = np.clip((yc - p[:, 1]) / yc, 0, 1)
    side = 1 / (1 + np.exp(-(p[:, 0] - J["Hips"][0]) / .035))
    C = np.zeros_like(W); I = names.index
    al = .62 * np.clip(drop * 1.9, 0, 1) if rl > 0 else .80 * np.clip(drop * 2.2, 0, 1)
    lo = np.clip((drop - .45) * 1.1, 0, .5)
    C[:, I("Hips")] = 1 - al
    for s, k in (("L", side), ("R", 1 - side)):
        C[:, I(s + "_UpperLeg")] = al * k * (1 - lo); C[:, I(s + "_LowerLeg")] = al * k * lo
    W = W * (1 - loose[:, None]) + C * loose[:, None]
    rib = np.zeros(n)
    if "ribbon" in cfg:
        arm = np.minimum.reduce([seg_dist(p, J["L_" + a], J["L_" + b])[0] for a, b in (("UpperArm", "LowerArm"), ("LowerArm", "Hand"), ("Hand", "Tip"))])
        rib = np.clip(cfg["ribbon"](p), 0, 1) * (arm > .045) * (part == 0)
        W[rib > 0] = 0; W[rib > 0, I("UpperChest")] = 1
    pinned = np.full(n, -1)
    for where, bone, kind in cfg.get("pin", []):      # stiff things: wings, a scabbard
        pinned[where(p) & (part != 2) & ((cc[:, 0] > 70) & (np.abs(cc[:, 2]) < 16) if kind == "white" else True)] = I(bone)
    # smooth along the surface, but never across parts
    from scipy.sparse import coo_matrix, diags
    ek = e[keep]; lk = 1 / (ln[keep] + .002)
    A = coo_matrix((np.r_[lk, lk], (np.r_[ek[:, 0], ek[:, 1]], np.r_[ek[:, 1], ek[:, 0]])), shape=(n, n)).tocsr()
    D = diags(1 / np.maximum(np.asarray(A.sum(1)).ravel(), 1e-9)) @ A
    for _ in range(cfg.get("smooth", 22)):
        W2 = D @ W; W = np.where(W2.sum(1, keepdims=True) > 0, .35 * W + .65 * W2, W)
    if "sleeve" in cfg:                              # wide sleeves hang from the upper arm, not from the forearm
        for s in "LR":
            d_ = np.minimum(seg_dist(p, J[s + "_UpperArm"], J[s + "_LowerArm"])[0], np.minimum(seg_dist(p, J[s + "_LowerArm"], J[s + "_Hand"])[0], seg_dist(p, J[s + "_Hand"], J[s + "_Tip"])[0]))
            k_ = np.clip((d_ - .045) / .05, 0, 1) * cfg["sleeve"] * (part == 0)
            for b_ in ("_LowerArm", "_Hand"):
                m_ = W[:, I(s + b_)] * k_; W[:, I(s + b_)] -= m_; W[:, I(s + "_UpperArm")] += .4 * m_; W[:, I("UpperChest")] += .6 * m_
    # both sides of thin cloth move together, otherwise the lining shows through
    from scipy.spatial import cKDTree
    arm_w = W[:, :H][:, armb[:H]].sum(1)
    cl = np.where((part == 0) & (arm_w < .3) & (loose > .02) | (part == 0) & (arm_w < .3) & (dist.min(0) > 1.0))[0]
    if len(cl) > 50:
        tr = cKDTree(p[cl]); nb = tr.query(p[cl], k=24, distance_upper_bound=.02)
        ok_ = np.isfinite(nb[0]); ix = np.where(ok_, nb[1], 0)
        for _ in range(4):
            X = W[cl][ix] * ok_[..., None]; W[cl] = X.sum(1) / ok_.sum(1)[:, None]
    # the head is stiff; long hair and veils follow the upper body more, the lower they hang
    low = np.clip((J["Neck"][1] - .01 - p[:, 1]) / .12, 0, 1) * .75
    W[part == 1] = 0; W[part == 1, H] = 1 - low[part == 1]; W[part == 1, I("UpperChest")] = low[part == 1]
    W[pinned >= 0] = 0; W[pinned >= 0, pinned[pinned >= 0]] = 1; loose = np.where(pinned >= 0, 0, loose)
    sway = np.maximum(loose * np.clip(drop * 1.3, 0, 1), rib)
    for _ in range(8): sway = .4 * sway + .6 * (D @ sway)
    if len(cl) > 50:
        for _ in range(3): sway[cl] = (sway[cl][ix] * ok_).sum(1) / ok_.sum(1)
    hair = np.clip((J["Head"][1] - p[:, 1]) / .25, 0, 1) * (part == 1) * cfg["hair_loose"]
    sway = np.where(part == 1, hair, sway)

    # ---- skin colour mask (arms, legs, chest; the head keeps its own colours)
    L, a, b = cc.T
    skin = np.clip((L - 52) / 10, 0, 1) * np.clip((a - 1) / 4, 0, 1) * np.clip((24 - a) / 4, 0, 1) * np.clip((b - 3) / 4, 0, 1) * np.clip((34 - b) / 6, 0, 1)

    bones = names + ["Head"]
    if cfg.get("fingers"):
        for s in "LR":
            hnd, tip = J[s + "_Hand"], J[s + "_Tip"]
            d = (tip - hnd); L_ = np.linalg.norm(d); d /= L_
            k1, k2 = hnd + d * L_ * .46, hnd + d * L_ * .74
            J[s + "_Middle1"], J[s + "_Middle2"] = k1, k2
            t = (p - hnd) @ d / L_
            f1, f2 = np.clip((t - .38) / .16, 0, 1), np.clip((t - .66) / .16, 0, 1)
            wh = W[:, I(s + "_Hand")].copy()
            W[:, I(s + "_Hand")] = wh * (1 - f1)
            W = np.column_stack([W, wh * f1 * (1 - f2), wh * f1 * f2]); bones += [s + "_Middle1", s + "_Middle2"]
            PARENT[s + "_Middle1"], PARENT[s + "_Middle2"] = s + "_Hand", s + "_Middle1"

    # ---- write: four weights per vertex, parts as separate surfaces
    W = W[inv]; top = np.argsort(-W, 1)[:, :4]; tw = np.take_along_axis(W, top, 1); tw /= tw.sum(1, keepdims=True)
    fp = np.array([np.bincount(part[t], minlength=3).argmax() for t in q])
    f, fp, more = patch(v, uv, col, W, inv, q, f, fp)
    if more:
        v, nrm, uv = np.vstack([v, more["v"]]), np.vstack([nrm, more["n"]]), np.vstack([uv, more["uv"]])
        W = np.vstack([W, more["w"]]); top = np.argsort(-W, 1)[:, :4]; tw = np.take_along_axis(W, top, 1); tw /= tw.sum(1, keepdims=True)
    rot = {}
    for bn in bones:
        k = bn.split("_")[-1]; sd = -1 if bn[0] == "R" else 1
        if k in ("UpperArm", "LowerArm", "Hand"): rot[bn] = align((sd, 0, 0), J[NEXT[bn]] - J[bn])
        elif k in ("UpperLeg", "LowerLeg"): rot[bn] = align((0, -1, 0), J[NEXT[bn]] - J[bn])
        elif k.startswith("Middle"): rot[bn] = rot[bn[0] + "_Hand"]
        else: rot[bn] = np.eye(3)
    info = {"sex": cfg["sex"], "bones": [], "parts": []}
    for bn in bones:
        o = J[bn]
        par = PARENT.get(bn)
        loc = rot[par].T @ (o - J[par]) if par else o
        info["bones"].append({"n": B + (bn if "_" in bn else "C_" + bn), "at": [round(float(x), 5) for x in loc], "p": [round(float(x), 5) for x in o],
                              "r": [round(float(x), 6) for x in rot[bn].T.ravel()]})     # columns of the basis
    raw = bytearray()
    sw = sway[inv]; sk = skin[inv] * (part[inv] == 0)
    if more: sw, sk = np.r_[sw, np.zeros(len(more["v"]))], np.r_[sk, more["skin"] * 0]
    for k, nm in ((0, "body"), (1, "head")):
        fk = f[fp == k]
        if not len(fk): continue
        us, ni = np.unique(fk, return_inverse=True)
        info["parts"].append({"n": nm, "v": len(us), "i": int(ni.size), "at": len(raw)})
        raw += v[us].astype("<f4").tobytes() + nrm[us].astype("<f4").tobytes() + np.column_stack([uv[us, 0], 1 - uv[us, 1]]).astype("<f4").tobytes()
        raw += (np.column_stack([sw[us], sk[us]]) * 255).astype("u1").tobytes() + top[us].astype("u1").tobytes() + np.round(tw[us] * 255).astype("u1").tobytes()
        raw += ni.reshape(-1, 3)[:, [0, 2, 1]].astype("<u4").tobytes()        # Godot: clockwise = front
    import gzip
    os.makedirs(out, exist_ok=True)
    open(f"{out}/{name}.cos", "wb").write(gzip.compress(bytes(raw), 9, mtime=0)); info["size"] = len(raw)
    json.dump(info, open(f"{out}/{name}.json", "w"), separators=(",", ":"))
    mt = m.visual.material
    tex = match_skin(tex, uv[:len(inv)], v, f[(f < len(inv)).all(1)], fp[(f < len(inv)).all(1)], J["Head"], name, cfg.get("tone", (1, 1, 1)))
    if cfg.get("blue"):                              # a white cape: the generator left grey and blue paint on its back
        from PIL import ImageDraw
        im = Image.new("L", tex.size, 0); dr = ImageDraw.Draw(im); P_ = np.column_stack([uv[:, 0] * tex.width, (1 - uv[:, 1]) * tex.height])
        for t in f[(v[f].mean(1)[:, 2] < .05) & (v[f].mean(1)[:, 1] < .8)]: dr.polygon([tuple(x) for x in P_[t]], fill=255)
        from PIL import ImageFilter
        im = im.filter(ImageFilter.MaxFilter(9))
        t_ = np.asarray(tex, float); q_ = lab(t_.reshape(-1, 3) / 255).reshape(t_.shape)
        plain = (np.hypot(q_[..., 1], q_[..., 2]) < 13) | (q_[..., 2] < -4) | (q_[..., 0] < 12)
        white = np.clip(172 + (q_[..., :1] - 50) * .5, 158, 200) * np.array([1, .985, .96])
        tex = Image.fromarray(np.where(((np.asarray(im) > 0) & plain)[..., None], white, t_).astype("u1"))
    if "lift" in cfg: tex = Image.fromarray(((np.asarray(tex, float) / 255) ** (1 / cfg["lift"]) * 255).astype("u1"))      # very dark textures
    tex.resize((2048, 2048), Image.LANCZOS).save(f"{out}/{name}_a.webp", quality=88)
    nt, orm = mt.normalTexture.convert("RGB").resize((1024, 1024), Image.LANCZOS), mt.metallicRoughnessTexture.convert("RGB").resize((1024, 1024), Image.LANCZOS)
    N, O = np.asarray(nt), np.asarray(orm)
    # r, g = normal, b = roughness, a = metal
    Image.fromarray(np.dstack([N[..., 0], N[..., 1], O[..., 1], O[..., 2]])).save(f"{out}/{name}_n.webp", quality=90, exact=True)
    # preview of the split and the weights
    pal = np.random.RandomState(4).rand(W.shape[1], 3)
    pc = np.array([[.5, .5, .5], [1, .2, .2], [.1, .9, .1]])[part[inv]]
    nv = len(pc); wc = (W @ pal)[:nv]
    for nm, c in (("part", pc), ("w", wc), ("sway", np.column_stack([sw, sk, sk * 0])[:nv])):
        trimesh.Trimesh(v[:nv], f[(f < nv).all(1)], vertex_colors=(c * 255).astype("u1"), process=False).export(f"{folder}/{name}_{nm}.glb")
    print(name, "faces", [(fp == i).sum() for i in range(3)], os.path.getsize(f"{out}/{name}.cos") // 1024, "KB")


if __name__ == "__main__":
    folder, out = sys.argv[1:3]
    for nm in sys.argv[3:] or CFG:
        build(nm, folder, out)
