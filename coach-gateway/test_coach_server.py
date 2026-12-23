import unittest
import copy
from coach_server import validate,verify,output_schema,authenticated

REQUEST={"version":1,"goal":1,"level":1,"priority":1,"recovery":1,"slots":[
    {"key":"d0i0","day":0,"group":"Peito","current":"pec_deck","options":[{"id":"pec_deck","familiar":2},{"id":"home_wall","familiar":0}]},
    {"key":"d0i1","day":0,"group":"Peito","current":"home_pushup","options":[{"id":"home_pushup","familiar":1},{"id":"home_wall","familiar":0}]}]}
class GatewayTests(unittest.TestCase):
    def test_schema_and_valid_response(self):
        r=validate(copy.deepcopy(REQUEST))
        self.assertEqual(output_schema(r)["properties"]["choices"]["properties"]["d0i0"]["enum"],["pec_deck","home_wall"])
        self.assertEqual(verify(r,{"choices":{"d0i0":"home_wall","d0i1":"home_pushup"}})["choices"]["d0i0"],"home_wall")
    def test_reject_extra_fields_and_invalid_enum(self):
        with self.assertRaises(ValueError):validate({**REQUEST,"weight":90})
        r=copy.deepcopy(REQUEST);r["slots"][0]["options"][0]["id"]="untrusted content"
        with self.assertRaises(ValueError):validate(r)
        with self.assertRaises(ValueError):verify(REQUEST,{"choices":{"d0i0":"invented","d0i1":"home_pushup"}})
        with self.assertRaises(ValueError):verify(REQUEST,{"choices":{"d0i0":"home_wall","d0i1":"home_wall"}})
    def test_auth(self):
        self.assertTrue(authenticated("Bearer abc","abc"))
        self.assertFalse(authenticated("Bearer abc","xyz"))
        self.assertFalse(authenticated("Bearer ",""))
if __name__=="__main__":unittest.main()
